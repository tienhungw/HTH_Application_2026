package DoAn2026.SocialService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.Common.Event.Payload.RunningPayloads.SosTriggeredPayload;
import DoAn2026.Common.Event.ProcessedEvent;
import DoAn2026.Common.Event.ProcessedEventRepository;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.Common.Utils.TextUtils;
import DoAn2026.SocialService.Client.SmsSender.SmsResult;
import DoAn2026.SocialService.Client.SmsSender;
import DoAn2026.SocialService.Client.UserServiceClient.EmergencyContactInfo;
import DoAn2026.SocialService.Client.UserServiceClient;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.PushProperties;
import DoAn2026.SocialService.Dto.Response.SosAlertResponse;
import DoAn2026.SocialService.Dto.Response.SosDeliveryResponse;
import DoAn2026.SocialService.Entity.SosAlert;
import DoAn2026.SocialService.Entity.SosDelivery;
import DoAn2026.SocialService.Enums.NotificationType;
import DoAn2026.SocialService.Enums.SosAlertStatus;
import DoAn2026.SocialService.Enums.SosChannel;
import DoAn2026.SocialService.Enums.SosDeliveryStatus;
import DoAn2026.SocialService.Exception.SocialErrorCode;
import DoAn2026.SocialService.Repository.FriendshipRepository;
import DoAn2026.SocialService.Repository.SosAlertRepository;
import DoAn2026.SocialService.Repository.SosDeliveryRepository;
import DoAn2026.SocialService.Service.NotificationService;
import DoAn2026.SocialService.Service.SosService;
import DoAn2026.SocialService.Service.UserCopyService;
import DoAn2026.SocialService.Utils.SosMessageBuilder;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Slf4j
@Service
public class SosServiceImpl implements SosService {

    static final String REFERENCE_SOS = "SOS";
    static final String UNKNOWN_RECIPIENT = "unknown";
    static final String NO_RECIPIENT = "none";
    static final String CONTACT_LOOKUP_FAILED = "không lấy được liên hệ khẩn cấp";
    private static final int NOTE_MAX_LENGTH = 200;
    private static final int ERROR_MAX_LENGTH = 500;

    private final SosAlertRepository alertRepository;
    private final SosDeliveryRepository deliveryRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final FriendshipRepository friendshipRepository;
    private final UserCopyService userCopyService;
    private final NotificationService notificationService;
    private final UserServiceClient userServiceClient;
    private final SmsSender smsSender;
    private final MessageSource messageSource;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    // Thông báo được render một lần lúc tạo cho link bản đồ: dùng ngôn ngữ chung như push
    private final Locale pushLocale;
    private final TransactionTemplate transaction;

    public SosServiceImpl(SosAlertRepository alertRepository,
                          SosDeliveryRepository deliveryRepository,
                          ProcessedEventRepository processedEventRepository,
                          FriendshipRepository friendshipRepository,
                          UserCopyService userCopyService,
                          NotificationService notificationService,
                          UserServiceClient userServiceClient,
                          SmsSender smsSender,
                          MessageSource messageSource,
                          ObjectMapper objectMapper,
                          PushProperties pushProperties,
                          Clock clock,
                          PlatformTransactionManager transactionManager) {
        this.alertRepository = alertRepository;
        this.deliveryRepository = deliveryRepository;
        this.processedEventRepository = processedEventRepository;
        this.friendshipRepository = friendshipRepository;
        this.userCopyService = userCopyService;
        this.notificationService = notificationService;
        this.userServiceClient = userServiceClient;
        this.smsSender = smsSender;
        this.messageSource = messageSource;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.pushLocale = Locale.forLanguageTag(pushProperties.getDefaultLanguage());
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /**
     * Lưu cảnh báo và commit TRƯỚC khi gửi SMS: lần giao lại thấy bản ghi đã có thì dừng, nên SMS (không rút lại
     * được) không bao giờ gửi hai lần. Đổi lại, nếu service chết giữa chừng thì cảnh báo nằm ở PROCESSING
     * và không được gửi lại: chấp nhận được vì người dùng vẫn thấy trạng thái trong lịch sử SOS.
     * Từ bước SMS trở đi không ném lỗi ra listener: ném ra chỉ khiến Kafka giao lại một event sẽ bị bỏ qua.
     */
    @Override
    public void handleTriggered(EventEnvelope<Object> envelope) {
        if (envelope == null || envelope.getEventId() == null) {
            log.warn("Ignoring {} message without eventId", KafkaTopics.SOS_TRIGGERED);
            return;
        }
        SosTriggeredPayload payload = envelope.payloadAs(objectMapper, SosTriggeredPayload.class);
        if (payload == null || payload.getSosId() == null || payload.getUserId() == null) {
            log.warn("Ignoring {} event {} without sosId/userId", KafkaTopics.SOS_TRIGGERED, envelope.getEventId());
            return;
        }
        Boolean created = transaction.execute(status -> createAlert(envelope.getEventId(), payload));
        if (!Boolean.TRUE.equals(created)) {
            log.info("SOS {} already handled, skipping redelivered event {}", payload.getSosId(), envelope.getEventId());
            return;
        }

        String name = displayNameOf(payload.getUserId());
        boolean smsSent = sendInitialSms(payload, name);
        int friendsNotified = notifyFriends(payload, name, envelope.getEventId());
        transaction.executeWithoutResult(status -> finish(payload.getSosId(), smsSent, friendsNotified));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<SosAlertResponse> getMyAlerts(int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        Page<SosAlert> alerts = alertRepository.findByUserIdOrderByTriggeredAtDesc(me, PageRequest.of(page, size));
        Map<String, SosAlertResponse> responses = toResponses(alerts.getContent());
        return PageResponse.from(alerts.map(a -> responses.get(a.getId())));
    }

    /**
     * Đóng cảnh báo trong transaction ngắn, rồi mới gửi SMS và thông báo (ngoài transaction):
     * không giữ khóa dòng trong lúc chờ User Service và nhà cung cấp SMS.
     */
    @Override
    public SosAlertResponse resolve(String alertId) {
        String me = SecurityUtils.getCurrentUserId();
        LocalDateTime now = TimeUtils.now(clock);
        Boolean smsWasSent = transaction.execute(status -> {
            SosAlert alert = alertRepository.findByIdAndUserIdForUpdate(alertId, me)
                    .orElseThrow(() -> new AppException(SocialErrorCode.SOS_ALERT_NOT_FOUND));
            if (alert.isResolved()) {
                throw new AppException(SocialErrorCode.SOS_ALERT_ALREADY_RESOLVED);
            }
            alert.setStatus(SosAlertStatus.RESOLVED);
            alert.setResolvedAt(now);
            return deliveryRepository.existsByAlertIdAndChannelAndStatusAndFollowUpFalse(
                    alertId, SosChannel.SMS, SosDeliveryStatus.SENT);
        });

        String name = displayNameOf(me);
        // Liên hệ khẩn cấp chưa từng nhận SMS SOS thì không cần nhận tin báo an toàn
        if (Boolean.TRUE.equals(smsWasSent)) {
            lookupContact(alertId, me, true)
                    .ifPresent(contact -> sendSms(alertId, contact.getPhoneNumber(), SosMessageBuilder.safe(name, now), true));
        }
        try {
            transaction.executeWithoutResult(status -> notificationService.notify(friendshipRepository.findFriendIds(me),
                    NotificationType.FRIEND_SOS_RESOLVED, me, REFERENCE_SOS, alertId.toString(),
                    Map.of("actorName", name), "sos-resolved:" + alertId));
        } catch (Exception e) {
            log.error("Failed to notify friends that SOS {} was resolved", alertId, e);
        }
        return transaction.execute(status -> toResponses(List.of(alertRepository.getReferenceById(alertId))).get(alertId));
    }

    // ---------- Các bước xử lý sos.triggered ----------

    private boolean createAlert(String eventId, SosTriggeredPayload payload) {
        if (alertRepository.existsById(payload.getSosId()) || processedEventRepository.existsById(eventId)) {
            return false;
        }
        String note = TextUtils.trimToNull(payload.getNote());
        alertRepository.save(SosAlert.builder()
                .id(payload.getSosId())
                .userId(payload.getUserId())
                .runId(payload.getRunId())
                .latitude(payload.getLatitude())
                .longitude(payload.getLongitude())
                .note(note == null ? null : TextUtils.preview(note, NOTE_MAX_LENGTH))
                .status(SosAlertStatus.PROCESSING)
                .triggeredAt(payload.getTriggeredAt() == null ? TimeUtils.now(clock) : payload.getTriggeredAt())
                .build());
        processedEventRepository.save(ProcessedEvent.builder()
                .eventId(eventId)
                .topic(KafkaTopics.SOS_TRIGGERED)
                .processedAt(TimeUtils.now(clock))
                .build());
        return true;
    }

    private boolean sendInitialSms(SosTriggeredPayload payload, String name) {
        Optional<EmergencyContactInfo> contact = lookupContact(payload.getSosId(), payload.getUserId(), false);
        if (contact.isEmpty()) {
            return false;
        }
        LocalDateTime triggeredAt = payload.getTriggeredAt() == null ? TimeUtils.now(clock) : payload.getTriggeredAt();
        String content = SosMessageBuilder.alert(name, triggeredAt, payload.getLatitude(), payload.getLongitude(),
                payload.getNote());
        return sendSms(payload.getSosId(), contact.get().getPhoneNumber(), content, false);
    }

    /**
     * Lỗi mạng/5xx của User Service: ghi FAILED và đi tiếp tới bước báo bạn bè, vì một kênh hỏng
     * không được làm mất kênh còn lại. Không có liên hệ: ghi SKIPPED.
     */
    private Optional<EmergencyContactInfo> lookupContact(String alertId, String userId, boolean followUp) {
        Optional<EmergencyContactInfo> contact;
        try {
            contact = userServiceClient.findDefaultEmergencyContact(userId)
                    .filter(c -> TextUtils.trimToNull(c.getPhoneNumber()) != null);
        } catch (Exception e) {
            log.warn("Cannot load emergency contact of user {} for SOS {}: {}", userId, alertId, e.getMessage());
            record(alertId, UNKNOWN_RECIPIENT, followUp, SosDeliveryStatus.FAILED, null, CONTACT_LOOKUP_FAILED);
            return Optional.empty();
        }
        if (contact.isEmpty()) {
            record(alertId, NO_RECIPIENT, followUp, SosDeliveryStatus.SKIPPED, null, null);
        }
        return contact;
    }

    private boolean sendSms(String alertId, String phone, String content, boolean followUp) {
        SmsResult result;
        try {
            result = smsSender.send(phone, content);
        } catch (Exception e) {
            // SmsSender không nên ném lỗi, nhưng một lỗi lạ cũng không được chặn bước báo bạn bè
            result = new SmsResult(false, null, e.getMessage());
        }
        record(alertId, TextUtils.maskPhone(phone), followUp,
                result.isSuccess() ? SosDeliveryStatus.SENT : SosDeliveryStatus.FAILED,
                result.getProviderMessageId(), result.getErrorMessage());
        return result.isSuccess();
    }

    private void record(String alertId, String recipient, boolean followUp, SosDeliveryStatus status,
                        String providerMessageId, String errorMessage) {
        transaction.executeWithoutResult(s -> deliveryRepository.save(SosDelivery.builder()
                .alert(alertRepository.getReferenceById(alertId))
                .channel(SosChannel.SMS)
                .recipient(recipient)
                .followUp(followUp)
                .status(status)
                .providerMessageId(providerMessageId)
                .errorMessage(errorMessage == null ? null : TextUtils.preview(errorMessage, ERROR_MAX_LENGTH))
                .build()));
    }

    private int notifyFriends(SosTriggeredPayload payload, String name, String eventId) {
        try {
            Integer notified = transaction.execute(status -> {
                List<String> friendIds = friendshipRepository.findFriendIds(payload.getUserId());
                if (friendIds.isEmpty()) {
                    return 0;
                }
                String mapUrl = SosMessageBuilder.mapUrl(payload.getLatitude(), payload.getLongitude());
                Map<String, String> params = new HashMap<>();
                params.put("actorName", name);
                params.put("time", SosMessageBuilder.timeOf(payload.getTriggeredAt()));
                params.put("mapUrl", mapUrl != null ? mapUrl
                        : messageSource.getMessage("social.sos.location_unknown", null, pushLocale));
                notificationService.notify(friendIds, NotificationType.FRIEND_SOS, payload.getUserId(), REFERENCE_SOS,
                        payload.getSosId().toString(), params, eventId);
                SosAlert alert = alertRepository.getReferenceById(payload.getSosId());
                for (String friendId : friendIds) {
                    deliveryRepository.save(SosDelivery.builder()
                            .alert(alert)
                            .channel(SosChannel.PUSH)
                            .recipient(friendId.toString())
                            .status(SosDeliveryStatus.SENT)
                            .build());
                }
                return friendIds.size();
            });
            return notified == null ? 0 : notified;
        } catch (Exception e) {
            log.error("Failed to notify friends of SOS {}", payload.getSosId(), e);
            return 0;
        }
    }

    private void finish(String sosId, boolean smsSent, int friendsNotified) {
        SosAlert alert = alertRepository.findById(sosId).orElse(null);
        // Người dùng đã bấm "đã an toàn" trong lúc đang gửi: giữ RESOLVED
        if (alert == null || alert.getStatus() != SosAlertStatus.PROCESSING) {
            return;
        }
        SosAlertStatus status = outcome(smsSent, friendsNotified);
        if (status == SosAlertStatus.FAILED) {
            log.warn("SOS {} of user {} reached nobody (no SMS sent, no friend notified)", sosId, alert.getUserId());
        }
        alert.setStatus(status);
    }

    static SosAlertStatus outcome(boolean smsSent, int friendsNotified) {
        if (smsSent && friendsNotified > 0) {
            return SosAlertStatus.SENT;
        }
        return smsSent || friendsNotified > 0 ? SosAlertStatus.PARTIAL : SosAlertStatus.FAILED;
    }

    // ---------- Chuyển sang response ----------

    private Map<String, SosAlertResponse> toResponses(List<SosAlert> alerts) {
        List<String> ids = alerts.stream().map(SosAlert::getId).toList();
        List<SosDelivery> deliveries = ids.isEmpty() ? List.of() : deliveryRepository.findByAlertIdInOrderByIdAsc(ids);

        // recipient của PUSH là userId: đổi sang tên hiển thị bằng một truy vấn IN
        List<String> friendIds = deliveries.stream()
                .filter(d -> d.getChannel() == SosChannel.PUSH)
                .map(d -> parseId(d.getRecipient()))
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<String, UserSummaryResponse> friends = friendIds.isEmpty() ? Map.of() : userCopyService.summaries(friendIds);

        Map<String, List<SosDeliveryResponse>> byAlert = new HashMap<>();
        for (SosDelivery delivery : deliveries) {
            byAlert.computeIfAbsent(delivery.getAlert().getId(), k -> new ArrayList<>())
                    .add(toDeliveryResponse(delivery, friends));
        }

        Map<String, SosAlertResponse> result = new HashMap<>();
        for (SosAlert alert : alerts) {
            result.put(alert.getId(), SosAlertResponse.builder()
                    .id(alert.getId())
                    .runId(alert.getRunId())
                    .latitude(alert.getLatitude())
                    .longitude(alert.getLongitude())
                    .mapUrl(SosMessageBuilder.mapUrl(alert.getLatitude(), alert.getLongitude()))
                    .note(alert.getNote())
                    .status(alert.getStatus())
                    .triggeredAt(alert.getTriggeredAt())
                    .resolvedAt(alert.getResolvedAt())
                    .deliveries(byAlert.getOrDefault(alert.getId(), List.of()))
                    .build());
        }
        return result;
    }

    private static SosDeliveryResponse toDeliveryResponse(SosDelivery delivery, Map<String, UserSummaryResponse> friends) {
        String recipient = delivery.getRecipient();
        if (delivery.getChannel() == SosChannel.PUSH) {
            UserSummaryResponse friend = friends.get(parseId(recipient));
            recipient = friend == null ? recipient : friend.getDisplayName();
        }
        return SosDeliveryResponse.builder()
                .channel(delivery.getChannel())
                .recipient(recipient)
                .followUp(delivery.isFollowUp())
                .status(delivery.getStatus())
                .createdAt(delivery.getCreatedAt())
                .build();
    }

    private String displayNameOf(String userId) {
        return userCopyService.displayNameOf(userCopyService.load(List.of(userId)).get(userId));
    }

    private static String parseId(String value) {
        try {
            return value == null ? null : Ids.normalize(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
