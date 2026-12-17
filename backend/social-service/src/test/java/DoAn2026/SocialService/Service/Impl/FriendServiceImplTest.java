package DoAn2026.SocialService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.Common.Enums.UserRole;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.SocialProperties;
import DoAn2026.SocialService.Dto.Request.SendFriendRequestRequest;
import DoAn2026.SocialService.Dto.Response.CreationResult;
import DoAn2026.SocialService.Dto.Response.FriendRequestResponse;
import DoAn2026.SocialService.Entity.Friendship;
import DoAn2026.SocialService.Entity.SocialUser;
import DoAn2026.SocialService.Enums.FriendshipStatus;
import DoAn2026.SocialService.Enums.NotificationType;
import DoAn2026.SocialService.Event.SocialEventPublisher;
import DoAn2026.SocialService.Exception.SocialErrorCode;
import DoAn2026.SocialService.Repository.FriendshipRepository;
import DoAn2026.SocialService.Repository.NotificationRepository;
import DoAn2026.SocialService.Repository.RunInvitationRepository;
import DoAn2026.SocialService.Repository.SocialUserRepository;
import DoAn2026.SocialService.Service.NotificationService;
import DoAn2026.SocialService.Service.RealtimePublisher;
import DoAn2026.SocialService.Service.UserCopyService;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class FriendServiceImplTest {

    private static final String ME = "aaaaaaaa-0000-0000-0000-000000000001";
    private static final String OTHER = "bbbbbbbb-0000-0000-0000-000000000002";
    private static final LocalDateTime NOW = TimeUtils.parse("2026-10-30T04:00:00Z");

    @Mock
    private FriendshipRepository friendshipRepository;
    @Mock
    private SocialUserRepository userRepository;
    @Mock
    private RunInvitationRepository runInvitationRepository;
    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private UserCopyService userCopyService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private RealtimePublisher realtimePublisher;
    @Mock
    private SocialEventPublisher eventPublisher;
    @Mock
    private PlatformTransactionManager transactionManager;

    private SocialProperties properties;
    private FriendServiceImpl service;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(ME, null, List.of()));
        properties = new SocialProperties();
        service = new FriendServiceImpl(friendshipRepository, userRepository, runInvitationRepository, notificationRepository,
                userCopyService, notificationService, realtimePublisher, eventPublisher, properties,
                Clock.fixed(TimeUtils.toInstant(NOW), ZoneOffset.UTC), transactionManager);
        when(userCopyService.requireAvailable(ME)).thenReturn(user(ME));
        when(userCopyService.requireAvailable(OTHER)).thenReturn(user(OTHER));
        when(userCopyService.summary(any())).thenReturn(new UserSummaryResponse(OTHER, "Other", null));
        when(userCopyService.load(any())).thenReturn(Map.of(ME, user(ME)));
        when(userCopyService.displayNameOf(any())).thenReturn("Me");
        when(friendshipRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void send_toSelf_isRejected() {
        assertErrorCode(() -> service.sendRequest(new SendFriendRequestRequest(ME)), SocialErrorCode.CANNOT_TARGET_SELF);
    }

    @Test
    void send_new_createsPendingNotifiesAndPublishes() {
        when(friendshipRepository.findPair(ME, OTHER)).thenReturn(Optional.empty());

        CreationResult<FriendRequestResponse> result = service.sendRequest(new SendFriendRequestRequest(OTHER));

        assertThat(result.isCreated()).isTrue();
        assertThat(result.getBody().getStatus()).isEqualTo(FriendshipStatus.PENDING);
        assertThat(result.getBody().isSentByMe()).isTrue();
        verify(notificationService).notify(eq(List.of(OTHER)), eq(NotificationType.FRIEND_REQUEST_RECEIVED), eq(ME),
                eq("USER"), eq(ME.toString()), anyMap(), isNull());
        verify(eventPublisher).publishFriendRequestSent(eq(ME), eq(OTHER), any());
    }

    @Test
    void send_whenOtherAlreadyRequested_autoAccepts() {
        Friendship incoming = Friendship.request(OTHER, ME);
        when(friendshipRepository.findPair(ME, OTHER)).thenReturn(Optional.of(incoming));

        CreationResult<FriendRequestResponse> result = service.sendRequest(new SendFriendRequestRequest(OTHER));

        assertThat(result.isCreated()).isFalse();
        assertThat(result.getBody().getStatus()).isEqualTo(FriendshipStatus.ACCEPTED);
        assertThat(incoming.getAcceptedAt()).isEqualTo(NOW);
        verify(notificationService).notify(eq(List.of(OTHER)), eq(NotificationType.FRIEND_REQUEST_ACCEPTED), eq(ME),
                any(), any(), anyMap(), isNull());
        verify(eventPublisher).publishFriendRequestAccepted(OTHER, ME, NOW);
        verify(friendshipRepository, never()).saveAndFlush(any());
    }

    @Test
    void send_twice_isRejected() {
        when(friendshipRepository.findPair(ME, OTHER)).thenReturn(Optional.of(Friendship.request(ME, OTHER)));

        assertErrorCode(() -> service.sendRequest(new SendFriendRequestRequest(OTHER)),
                SocialErrorCode.FRIEND_REQUEST_ALREADY_SENT);
    }

    @Test
    void send_toFriend_isRejected() {
        Friendship friends = Friendship.request(ME, OTHER);
        friends.accept(NOW);
        when(friendshipRepository.findPair(ME, OTHER)).thenReturn(Optional.of(friends));

        assertErrorCode(() -> service.sendRequest(new SendFriendRequestRequest(OTHER)), SocialErrorCode.ALREADY_FRIENDS);
    }

    @Test
    void send_whenOtherHasTooManyFriends_isRejected() {
        when(friendshipRepository.findPair(ME, OTHER)).thenReturn(Optional.empty());
        when(friendshipRepository.countFriends(OTHER)).thenReturn((long) properties.getMaxFriends());

        assertThatThrownBy(() -> service.sendRequest(new SendFriendRequestRequest(OTHER)))
                .isInstanceOfSatisfying(AppException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(SocialErrorCode.FRIEND_LIMIT_EXCEEDED);
                    assertThat(ex.getArgs()).containsExactly(1000);
                });
    }

    @Test
    void send_tooManyPending_isRejected() {
        when(friendshipRepository.findPair(ME, OTHER)).thenReturn(Optional.empty());
        when(friendshipRepository.countPendingSent(ME)).thenReturn(100L);

        assertErrorCode(() -> service.sendRequest(new SendFriendRequestRequest(OTHER)),
                SocialErrorCode.PENDING_REQUEST_LIMIT_EXCEEDED);
    }

    @Test
    void accept_requestISentMyself_isNotFound() {
        when(friendshipRepository.findPair(OTHER, ME)).thenReturn(Optional.of(Friendship.request(ME, OTHER)));

        assertErrorCode(() -> service.acceptRequest(OTHER), SocialErrorCode.FRIEND_REQUEST_NOT_FOUND);
    }

    @Test
    void internalCheck_selfIsNeverFriend_otherwiseAsksRepository() {
        // Trước đây InternalSocialServiceImpl, nay gộp vào FriendService
        assertThat(service.checkFriendship(ME, ME).isFriends()).isFalse();
        when(friendshipRepository.areFriends(ME, OTHER)).thenReturn(true);
        assertThat(service.checkFriendship(ME, OTHER).isFriends()).isTrue();
    }

    @Test
    void internalFriendIds_areCappedAtMaxFriends() {
        properties.setMaxFriends(2);
        when(friendshipRepository.findFriendIds(ME)).thenReturn(List.of(UUID.randomUUID().toString(), UUID.randomUUID().toString(), UUID.randomUUID().toString()));

        assertThat(service.getFriendIds(ME)).hasSize(2);
    }

    @Test
    void unfriend_cancelsPendingRunInvitations() {
        Friendship friends = Friendship.request(ME, OTHER);
        friends.accept(NOW);
        when(friendshipRepository.findPair(ME, OTHER)).thenReturn(Optional.of(friends));

        service.unfriend(OTHER);

        verify(friendshipRepository).delete(friends);
        verify(runInvitationRepository).cancelPendingBetween(ME, OTHER, NOW);
    }

    private static SocialUser user(String id) {
        return SocialUser.builder().userId(id).displayName("U").role(UserRole.USER).accountStatus(AccountStatus.ACTIVE).build();
    }

    private static void assertErrorCode(Runnable action, SocialErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(expected);
    }
}
