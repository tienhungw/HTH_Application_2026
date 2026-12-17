package DoAn2026.SocialService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.TextUtils;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.SocialProperties;
import DoAn2026.SocialService.Dto.Request.CreateRunInvitationRequest;
import DoAn2026.SocialService.Dto.Response.RunInvitationResponse;
import DoAn2026.SocialService.Entity.RunInvitation;
import DoAn2026.SocialService.Enums.NotificationType;
import DoAn2026.SocialService.Enums.RunInvitationStatus;
import DoAn2026.SocialService.Exception.SocialErrorCode;
import DoAn2026.SocialService.Mapper.SocialMapper;
import DoAn2026.SocialService.Repository.FriendshipRepository;
import DoAn2026.SocialService.Repository.RunInvitationRepository;
import DoAn2026.SocialService.Service.NotificationService;
import DoAn2026.SocialService.Service.RunInvitationService;
import DoAn2026.SocialService.Service.UserCopyService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class RunInvitationServiceImpl implements RunInvitationService {

    static final String REFERENCE_RUN_INVITATION = "RUN_INVITATION";

    private final RunInvitationRepository invitationRepository;
    private final FriendshipRepository friendshipRepository;
    private final UserCopyService userCopyService;
    private final NotificationService notificationService;
    private final SocialProperties properties;
    private final Clock clock;
    private final DoAn2026.SocialService.Service.MessageService messageService;

    @Override
    @Transactional
    public RunInvitationResponse createInvitation(CreateRunInvitationRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        String invitee = request.getInviteeId();
        if (me.equals(invitee)) {
            throw new AppException(SocialErrorCode.CANNOT_TARGET_SELF);
        }
        userCopyService.requireAvailable(invitee);
        // Chỉ mời bạn bè: tránh người lạ dùng lời mời chạy để làm phiền
        if (!friendshipRepository.areFriends(me, invitee)) {
            throw new AppException(SocialErrorCode.NOT_FRIENDS);
        }
        LocalDateTime now = TimeUtils.now(clock);
        LocalDateTime scheduledAt = request.getScheduledAt();
        if (scheduledAt != null) {
            validateSchedule(scheduledAt, now);
        }
        if (invitationRepository.existsByInviterIdAndInviteeIdAndStatus(me, invitee, RunInvitationStatus.PENDING)) {
            throw new AppException(SocialErrorCode.RUN_INVITATION_ALREADY_PENDING);
        }

        RunInvitation invitation;
        try {
            invitation = invitationRepository.saveAndFlush(RunInvitation.builder()
                    .inviterId(me)
                    .inviteeId(invitee)
                    .message(TextUtils.trimToNull(request.getMessage()))
                    .scheduledAt(scheduledAt)
                    .routeId(TextUtils.trimToNull(request.getRouteId()))
                    .routeDistanceMeters(request.getRouteDistanceMeters())
                    .routePolyline(TextUtils.trimToNull(request.getRoutePolyline()))
                    .status(RunInvitationStatus.PENDING)
                    // Có hẹn giờ thì hết hạn đúng giờ hẹn, không thì sau thời gian mặc định
                    .expiresAt(scheduledAt != null ? scheduledAt : now.plus(properties.getRunInvitationDefaultTtl()))
                    .build());
        } catch (DataIntegrityViolationException e) {
            // Hai request đồng thời: unique ux_run_inv_pending chặn lại
            throw new AppException(SocialErrorCode.RUN_INVITATION_ALREADY_PENDING);
        }
        notify(invitation, List.of(invitee), NotificationType.RUN_INVITATION_RECEIVED, me);
        // Thẻ "Lời mời chạy" trong đoạn chat của hai người (cùng transaction với lời mời)
        messageService.postRunInvitation(invitation);
        return toResponse(invitation);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<RunInvitationResponse> getReceived(RunInvitationStatus status, int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        Pageable pageable = PageRequest.of(page, size);
        return toPage(status == null
                ? invitationRepository.findByInviteeIdOrderByCreatedAtDesc(me, pageable)
                : invitationRepository.findByInviteeIdAndStatusOrderByCreatedAtDesc(me, status, pageable));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<RunInvitationResponse> getSent(RunInvitationStatus status, int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        Pageable pageable = PageRequest.of(page, size);
        return toPage(status == null
                ? invitationRepository.findByInviterIdOrderByCreatedAtDesc(me, pageable)
                : invitationRepository.findByInviterIdAndStatusOrderByCreatedAtDesc(me, status, pageable));
    }

    // noRollbackFor: lời mời quá hạn được chuyển EXPIRED và lưu lại, rồi mới báo lỗi cho người dùng
    @Override
    @Transactional(noRollbackFor = AppException.class)
    public RunInvitationResponse accept(Long invitationId) {
        String me = SecurityUtils.getCurrentUserId();
        RunInvitation invitation = loadForInvitee(invitationId, me);
        ensureNotExpired(invitation);
        invitation.accept(TimeUtils.now(clock));
        notify(invitation, List.of(invitation.getInviterId()), NotificationType.RUN_INVITATION_ACCEPTED, me);
        return toResponse(invitation);
    }

    @Override
    @Transactional(noRollbackFor = AppException.class)
    public RunInvitationResponse decline(Long invitationId) {
        String me = SecurityUtils.getCurrentUserId();
        RunInvitation invitation = loadForInvitee(invitationId, me);
        ensureNotExpired(invitation);
        invitation.decline(TimeUtils.now(clock));
        notify(invitation, List.of(invitation.getInviterId()), NotificationType.RUN_INVITATION_DECLINED, me);
        return toResponse(invitation);
    }

    @Override
    @Transactional
    public RunInvitationResponse cancel(Long invitationId) {
        String me = SecurityUtils.getCurrentUserId();
        RunInvitation invitation = invitationRepository.findById(invitationId)
                .filter(i -> i.getInviterId().equals(me))
                .orElseThrow(() -> new AppException(SocialErrorCode.RUN_INVITATION_NOT_FOUND));
        invitation.cancel(TimeUtils.now(clock));
        return toResponse(invitation);
    }

    void validateSchedule(LocalDateTime scheduledAt, LocalDateTime now) {
        LocalDateTime earliest = now.plus(properties.getRunInvitationMinScheduleAhead());
        LocalDateTime latest = now.plus(properties.getRunInvitationMaxScheduleAhead());
        if (scheduledAt.isBefore(earliest) || scheduledAt.isAfter(latest)) {
            throw new AppException(SocialErrorCode.INVALID_SCHEDULE_TIME,
                    properties.getRunInvitationMaxScheduleAhead().getDays());
        }
    }

    // Người khác hỏi lời mời không phải của mình: trả NOT_FOUND để không lộ lời mời tồn tại
    private RunInvitation loadForInvitee(Long invitationId, String me) {
        return invitationRepository.findById(invitationId)
                .filter(i -> i.getInviteeId().equals(me))
                .orElseThrow(() -> new AppException(SocialErrorCode.RUN_INVITATION_NOT_FOUND));
    }

    // Job hết hạn chạy 5 phút một lần nên có thể chưa kịp đánh dấu: kiểm tra lại ở đây
    private void ensureNotExpired(RunInvitation invitation) {
        LocalDateTime now = TimeUtils.now(clock);
        if (invitation.isPending() && invitation.isExpiredAt(now)) {
            invitation.expire(now);
            invitationRepository.saveAndFlush(invitation);
            throw new AppException(SocialErrorCode.RUN_INVITATION_NOT_PENDING);
        }
    }

    private void notify(RunInvitation invitation, List<String> recipients, NotificationType type, String actorId) {
        notificationService.notify(recipients, type, actorId, REFERENCE_RUN_INVITATION, invitation.getId().toString(),
                Map.of("actorName", userCopyService.displayNameOf(userCopyService.load(List.of(actorId)).get(actorId))),
                null);
    }

    private RunInvitationResponse toResponse(RunInvitation invitation) {
        Map<String, UserSummaryResponse> users = userCopyService.summaries(
                List.of(invitation.getInviterId(), invitation.getInviteeId()));
        return SocialMapper.toRunInvitation(invitation, users);
    }

    private PageResponse<RunInvitationResponse> toPage(Page<RunInvitation> page) {
        Map<String, UserSummaryResponse> users = userCopyService.summaries(page.getContent().stream()
                .flatMap(i -> java.util.stream.Stream.of(i.getInviterId(), i.getInviteeId()))
                .distinct()
                .toList());
        return PageResponse.from(page.map(i -> SocialMapper.toRunInvitation(i, users)));
    }
}
