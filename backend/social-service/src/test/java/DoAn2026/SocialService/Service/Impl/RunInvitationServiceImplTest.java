package DoAn2026.SocialService.Service.Impl;

import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.Common.Utils.TimeUtils;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.SocialProperties;
import DoAn2026.SocialService.Dto.Request.CreateRunInvitationRequest;
import DoAn2026.SocialService.Entity.RunInvitation;
import DoAn2026.SocialService.Enums.NotificationType;
import DoAn2026.SocialService.Enums.RunInvitationStatus;
import DoAn2026.SocialService.Exception.SocialErrorCode;
import DoAn2026.SocialService.Repository.FriendshipRepository;
import DoAn2026.SocialService.Repository.RunInvitationRepository;
import DoAn2026.SocialService.Service.MessageService;
import DoAn2026.SocialService.Service.NotificationService;
import DoAn2026.SocialService.Service.UserCopyService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Mời chạy: chỉ bạn bè, không trùng lời mời đang chờ, giữ tuyến đường đã chọn, báo người được mời và đăng thẻ
 * "Lời mời chạy" vào đoạn chat; chấp nhận / từ chối báo lại người mời; quá hạn thì chuyển EXPIRED.
 */
class RunInvitationServiceImplTest {

    private static final LocalDateTime NOW = TimeUtils.parse("2026-12-03T02:00:00Z");
    private static final String ME = Ids.newId();
    private static final String FRIEND = Ids.newId();

    private RunInvitationRepository repository;
    private FriendshipRepository friendships;
    private UserCopyService users;
    private NotificationService notifications;
    private MessageService messages;
    private RunInvitationServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(RunInvitationRepository.class);
        friendships = mock(FriendshipRepository.class);
        users = mock(UserCopyService.class);
        notifications = mock(NotificationService.class);
        messages = mock(MessageService.class);
        service = new RunInvitationServiceImpl(repository, friendships, users, notifications, new SocialProperties(),
                Clock.fixed(TimeUtils.toInstant(NOW), ZoneOffset.UTC), messages);
        when(users.load(any())).thenReturn(Map.of());
        when(users.displayNameOf(any())).thenReturn("Minh Anh");
        when(users.summaries(any())).thenReturn(Map.of());
        when(repository.saveAndFlush(any())).thenAnswer(inv -> {
            RunInvitation saved = inv.getArgument(0);
            saved.setId(42L);
            saved.setCreatedAt(NOW);
            return saved;
        });
        loginAs(ME);
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static CreateRunInvitationRequest request(LocalDateTime scheduledAt) {
        CreateRunInvitationRequest request = new CreateRunInvitationRequest();
        request.setInviteeId(FRIEND);
        request.setMessage("  Chạy Hồ Tây nhé  ");
        request.setScheduledAt(scheduledAt);
        request.setRouteId(" route-7 ");
        request.setRouteDistanceMeters(5200);
        request.setRoutePolyline("_p~iF~ps|U_ulLnnqC");
        return request;
    }

    @Test
    void create_withRoute_savesRouteNotifiesInviteeAndPostsChatCard() {
        LocalDateTime at = NOW.plus(Duration.ofHours(3));
        when(friendships.areFriends(ME, FRIEND)).thenReturn(true);

        service.createInvitation(request(at));

        ArgumentCaptor<RunInvitation> saved = ArgumentCaptor.forClass(RunInvitation.class);
        verify(repository).saveAndFlush(saved.capture());
        RunInvitation invitation = saved.getValue();
        assertThat(invitation.getInviterId()).isEqualTo(ME);
        assertThat(invitation.getInviteeId()).isEqualTo(FRIEND);
        assertThat(invitation.getMessage()).isEqualTo("Chạy Hồ Tây nhé");
        assertThat(invitation.getRouteId()).isEqualTo("route-7");
        assertThat(invitation.getRouteDistanceMeters()).isEqualTo(5200);
        assertThat(invitation.getRoutePolyline()).isEqualTo("_p~iF~ps|U_ulLnnqC");
        assertThat(invitation.getStatus()).isEqualTo(RunInvitationStatus.PENDING);
        // Có giờ hẹn: hết hạn đúng giờ hẹn
        assertThat(invitation.getExpiresAt()).isEqualTo(at);

        verify(notifications).notify(eq(List.of(FRIEND)), eq(NotificationType.RUN_INVITATION_RECEIVED), eq(ME),
                eq(RunInvitationServiceImpl.REFERENCE_RUN_INVITATION), eq("42"), anyMap(), isNull());
        verify(messages).postRunInvitation(invitation);
    }

    @Test
    void create_withoutSchedule_expiresAfterDefaultTtl() {
        when(friendships.areFriends(ME, FRIEND)).thenReturn(true);

        service.createInvitation(request(null));

        ArgumentCaptor<RunInvitation> saved = ArgumentCaptor.forClass(RunInvitation.class);
        verify(repository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getExpiresAt()).isEqualTo(NOW.plus(new SocialProperties().getRunInvitationDefaultTtl()));
    }

    @Test
    void create_toSelf_isRejected() {
        CreateRunInvitationRequest request = request(null);
        request.setInviteeId(ME);

        assertError(() -> service.createInvitation(request), SocialErrorCode.CANNOT_TARGET_SELF);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void create_toNonFriend_isRejected_andNothingIsPosted() {
        when(friendships.areFriends(ME, FRIEND)).thenReturn(false);

        assertError(() -> service.createInvitation(request(null)), SocialErrorCode.NOT_FRIENDS);
        verify(repository, never()).saveAndFlush(any());
        verify(messages, never()).postRunInvitation(any());
    }

    @Test
    void create_whilePreviousStillPending_isRejected() {
        when(friendships.areFriends(ME, FRIEND)).thenReturn(true);
        when(repository.existsByInviterIdAndInviteeIdAndStatus(ME, FRIEND, RunInvitationStatus.PENDING)).thenReturn(true);

        assertError(() -> service.createInvitation(request(null)), SocialErrorCode.RUN_INVITATION_ALREADY_PENDING);
        verify(messages, never()).postRunInvitation(any());
    }

    @Test
    void create_concurrentDuplicate_hitsUniqueIndex_isAlreadyPending() {
        when(friendships.areFriends(ME, FRIEND)).thenReturn(true);
        doThrow(new DataIntegrityViolationException("ux_run_inv_pending")).when(repository).saveAndFlush(any());

        assertError(() -> service.createInvitation(request(null)), SocialErrorCode.RUN_INVITATION_ALREADY_PENDING);
        verify(notifications, never()).notify(any(), any(), anyString(), anyString(), anyString(), anyMap(), any());
        verify(messages, never()).postRunInvitation(any());
    }

    @Test
    void create_scheduleTooSoon_isRejected() {
        when(friendships.areFriends(ME, FRIEND)).thenReturn(true);

        assertError(() -> service.createInvitation(request(NOW.plus(Duration.ofMinutes(2)))),
                SocialErrorCode.INVALID_SCHEDULE_TIME);
    }

    @Test
    void accept_byInvitee_notifiesInviter() {
        RunInvitation invitation = pending(NOW.plus(Duration.ofHours(1)));
        loginAs(FRIEND);

        service.accept(9L);

        assertThat(invitation.getStatus()).isEqualTo(RunInvitationStatus.ACCEPTED);
        verify(notifications).notify(eq(List.of(ME)), eq(NotificationType.RUN_INVITATION_ACCEPTED), eq(FRIEND),
                eq(RunInvitationServiceImpl.REFERENCE_RUN_INVITATION), eq("9"), anyMap(), isNull());
    }

    @Test
    void decline_byInvitee_notifiesInviter() {
        RunInvitation invitation = pending(NOW.plus(Duration.ofHours(1)));
        loginAs(FRIEND);

        service.decline(9L);

        assertThat(invitation.getStatus()).isEqualTo(RunInvitationStatus.DECLINED);
        verify(notifications).notify(eq(List.of(ME)), eq(NotificationType.RUN_INVITATION_DECLINED), eq(FRIEND),
                eq(RunInvitationServiceImpl.REFERENCE_RUN_INVITATION), eq("9"), anyMap(), isNull());
    }

    @Test
    void accept_afterExpiry_marksExpiredAndFails() {
        RunInvitation invitation = pending(NOW.minus(Duration.ofMinutes(1)));
        loginAs(FRIEND);

        assertError(() -> service.accept(9L), SocialErrorCode.RUN_INVITATION_NOT_PENDING);
        assertThat(invitation.getStatus()).isEqualTo(RunInvitationStatus.EXPIRED);
        verify(repository).saveAndFlush(invitation);
        verify(notifications, never()).notify(any(), any(), anyString(), anyString(), anyString(), anyMap(), any());
    }

    @Test
    void cancel_byInviter_cancels() {
        RunInvitation invitation = pending(NOW.plus(Duration.ofHours(1)));

        service.cancel(9L);

        assertThat(invitation.getStatus()).isEqualTo(RunInvitationStatus.CANCELLED);
    }

    private RunInvitation pending(LocalDateTime expiresAt) {
        RunInvitation invitation = RunInvitation.builder()
                .id(9L).inviterId(ME).inviteeId(FRIEND).status(RunInvitationStatus.PENDING)
                .expiresAt(expiresAt).createdAt(NOW.minus(Duration.ofHours(1))).build();
        when(repository.findById(9L)).thenReturn(Optional.of(invitation));
        return invitation;
    }

    private static void loginAs(String userId) {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(userId, null, List.of()));
    }

    private static void assertError(Runnable action, SocialErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(AppException.class, e -> assertThat(e.getErrorCode()).isEqualTo(expected));
    }
}
