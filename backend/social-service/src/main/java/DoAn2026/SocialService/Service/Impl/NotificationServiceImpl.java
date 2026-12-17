package DoAn2026.SocialService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.TransactionUtils;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.PushProperties;
import DoAn2026.SocialService.Dto.Realtime.RealtimeNotificationEvent;
import DoAn2026.SocialService.Dto.Response.MarkAllReadResponse;
import DoAn2026.SocialService.Dto.Response.NotificationResponse;
import DoAn2026.SocialService.Dto.Response.UnreadNotificationCountResponse;
import DoAn2026.SocialService.Entity.Notification;
import DoAn2026.SocialService.Entity.SocialUser;
import DoAn2026.SocialService.Enums.NotificationType;
import DoAn2026.SocialService.Exception.SocialErrorCode;
import DoAn2026.SocialService.Repository.NotificationRepository;
import DoAn2026.SocialService.Service.NotificationService;
import DoAn2026.SocialService.Service.PushService;
import DoAn2026.SocialService.Service.RealtimePublisher;
import DoAn2026.SocialService.Service.UserCopyService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Slf4j
/**
 * Tạo, gửi (STOMP + push) và đọc thông báo. Gộp NotificationServiceImpl và NotificationInboxServiceImpl.
 */
@Service
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserCopyService userCopyService;
    private final RealtimePublisher realtimePublisher;
    private final PushService pushService;
    private final MessageSource messageSource;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    // Social không biết ngôn ngữ của từng người: STOMP và push dùng một ngôn ngữ chung, REST dịch theo Accept-Language
    private final Locale pushLocale;

    public NotificationServiceImpl(NotificationRepository notificationRepository,
                                   UserCopyService userCopyService,
                                   RealtimePublisher realtimePublisher,
                                   PushService pushService,
                                   MessageSource messageSource,
                                   ObjectMapper objectMapper,
                                   PushProperties pushProperties,
                                   Clock clock) {
        this.notificationRepository = notificationRepository;
        this.userCopyService = userCopyService;
        this.realtimePublisher = realtimePublisher;
        this.pushService = pushService;
        this.messageSource = messageSource;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.pushLocale = Locale.forLanguageTag(pushProperties.getDefaultLanguage());
    }

    @Override
    @Transactional
    public int notify(Collection<String> recipientIds, NotificationType type, String actorId, String referenceType,
                      String referenceId, Map<String, String> params, String sourceEventId) {
        Set<String> candidates = new LinkedHashSet<>(recipientIds);
        candidates.remove(null);
        if (actorId != null) {
            candidates.remove(actorId);
        }
        if (candidates.isEmpty()) {
            return 0;
        }
        Map<String, String> safeParams = params == null ? Map.of() : params;
        String paramsJson = toJson(safeParams);
        LocalDateTime now = TimeUtils.now(clock);

        List<Notification> created = new ArrayList<>();
        Map<String, SocialUser> users = userCopyService.load(candidates);
        for (String recipientId : candidates) {
            SocialUser recipient = users.get(recipientId);
            if (recipient == null || !recipient.isActive()) {
                continue;
            }
            // ON CONFLICT DO NOTHING: trùng event thì bỏ qua người này (id null), không làm rollback cả lô
            Long id = notificationRepository.insertIgnoringDuplicate(recipientId, type.name(), actorId, referenceType,
                    referenceId, paramsJson, sourceEventId, now);
            if (id != null) {
                created.add(Notification.builder()
                        .id(id)
                        .recipientId(recipientId)
                        .type(type)
                        .actorId(actorId)
                        .referenceType(referenceType)
                        .referenceId(referenceId)
                        .params(new HashMap<>(safeParams))
                        .createdAt(now)
                        .build());
            }
        }
        if (!created.isEmpty()) {
            TransactionUtils.runAfterCommit(() -> deliver(created, type, actorId, referenceType, referenceId, safeParams));
        }
        return created.size();
    }

    // Chạy sau commit: client không bao giờ nhận thông báo chưa lưu
    private void deliver(List<Notification> created, NotificationType type, String actorId, String referenceType,
                         String referenceId, Map<String, String> params) {
        Map<String, UserSummaryResponse> actors = actorId == null ? Map.of() : userCopyService.summaries(List.of(actorId));
        List<String> recipients = new ArrayList<>(created.size());
        for (Notification notification : created) {
            recipients.add(notification.getRecipientId());
            long unread = notificationRepository.countByRecipientIdAndReadFalse(notification.getRecipientId());
            realtimePublisher.send(notification.getRecipientId(), RealtimePublisher.NOTIFICATIONS,
                    new RealtimeNotificationEvent(toResponse(notification, actors, pushLocale), unread));
        }
        Map<String, String> data = new HashMap<>();
        data.put("type", type.name());
        if (referenceType != null) {
            data.put("referenceType", referenceType);
        }
        if (referenceId != null) {
            data.put("referenceId", referenceId);
        }
        pushService.sendToUsers(recipients, renderTitle(type, params, pushLocale), renderBody(type, params, pushLocale), data);
    }

    @Override
    public NotificationResponse toResponse(Notification notification, Map<String, UserSummaryResponse> actors, Locale locale) {
        Map<String, String> params = notification.getParams() == null ? Map.of() : notification.getParams();
        return NotificationResponse.builder()
                .id(notification.getId())
                .type(notification.getType())
                .title(renderTitle(notification.getType(), params, locale))
                .body(renderBody(notification.getType(), params, locale))
                .actor(notification.getActorId() == null ? null : actors.get(notification.getActorId()))
                .referenceType(notification.getReferenceType())
                .referenceId(notification.getReferenceId())
                .read(notification.isRead())
                .createdAt(notification.getCreatedAt())
                .build();
    }

    @Override
    public String renderTitle(NotificationType type, Map<String, String> params, Locale locale) {
        return messageSource.getMessage(type.titleKey(), args(type, params), type.titleKey(), locale);
    }

    @Override
    public String renderBody(NotificationType type, Map<String, String> params, Locale locale) {
        return messageSource.getMessage(type.bodyKey(), args(type, params), type.bodyKey(), locale);
    }

    // Tham số theo đúng thứ tự khai báo trong NotificationType ({0}, {1}...); thiếu thì để trống
    static Object[] args(NotificationType type, Map<String, String> params) {
        return type.getParamNames().stream()
                .map(name -> params == null ? "" : params.getOrDefault(name, ""))
                .toArray();
    }

    // ---------- Hộp thông báo của người dùng hiện tại (trước đây NotificationInboxService) ----------

    @Override
    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> getNotifications(boolean unreadOnly, int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        PageRequest pageable = PageRequest.of(page, size);
        Page<Notification> notifications = unreadOnly
                ? notificationRepository.findByRecipientIdAndReadFalseOrderByCreatedAtDesc(me, pageable)
                : notificationRepository.findByRecipientIdOrderByCreatedAtDesc(me, pageable);
        // Tên và avatar người gây ra thông báo: một truy vấn IN cho cả trang
        List<String> actorIds = notifications.getContent().stream()
                .map(Notification::getActorId).filter(Objects::nonNull).distinct().toList();
        Map<String, UserSummaryResponse> actors = actorIds.isEmpty() ? Map.of() : userCopyService.summaries(actorIds);
        Locale locale = LocaleContextHolder.getLocale();
        return PageResponse.from(notifications.map(n -> toResponse(n, actors, locale)));
    }

    @Override
    @Transactional(readOnly = true)
    public UnreadNotificationCountResponse getUnreadCount() {
        String me = SecurityUtils.getCurrentUserId();
        return new UnreadNotificationCountResponse(notificationRepository.countByRecipientIdAndReadFalse(me));
    }

    @Override
    @Transactional
    public NotificationResponse markRead(Long notificationId) {
        String me = SecurityUtils.getCurrentUserId();
        Notification notification = loadOwn(notificationId, me);
        boolean changed = !notification.isRead();
        // Đã đọc rồi thì giữ nguyên mốc readAt cũ
        notification.markRead(TimeUtils.now(clock));
        if (changed) {
            pushUnreadCountAfterCommit(me);
        }
        Map<String, UserSummaryResponse> actors = notification.getActorId() == null
                ? Map.of() : userCopyService.summaries(List.of(notification.getActorId()));
        return toResponse(notification, actors, LocaleContextHolder.getLocale());
    }

    @Override
    @Transactional
    public MarkAllReadResponse markAllRead() {
        String me = SecurityUtils.getCurrentUserId();
        int updated = notificationRepository.markAllRead(me, TimeUtils.now(clock));
        if (updated > 0) {
            pushUnreadCountAfterCommit(me);
        }
        return new MarkAllReadResponse(updated);
    }

    @Override
    @Transactional
    public void delete(Long notificationId) {
        String me = SecurityUtils.getCurrentUserId();
        Notification notification = loadOwn(notificationId, me);
        notificationRepository.delete(notification);
        if (!notification.isRead()) {
            pushUnreadCountAfterCommit(me);
        }
    }

    // Của người khác cũng trả NOT_FOUND: không lộ id thông báo có tồn tại hay không
    private Notification loadOwn(Long notificationId, String me) {
        return notificationRepository.findByIdAndRecipientId(notificationId, me)
                .orElseThrow(() -> new AppException(SocialErrorCode.NOTIFICATION_NOT_FOUND));
    }

    /**
     * Các thiết bị khác của cùng người đang mở app cập nhật số trên icon chuông. Đếm lại sau commit
     * để không gửi con số của dữ liệu chưa lưu.
     */
    private void pushUnreadCountAfterCommit(String me) {
        TransactionUtils.runAfterCommit(() -> realtimePublisher.send(me, RealtimePublisher.NOTIFICATIONS,
                new RealtimeNotificationEvent(null, notificationRepository.countByRecipientIdAndReadFalse(me))));
    }

    private String toJson(Map<String, String> params) {
        try {
            return objectMapper.writeValueAsString(params);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialise notification params", e);
        }
    }
}
