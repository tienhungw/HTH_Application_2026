package DoAn2026.ClubService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Client.SocialClient;
import DoAn2026.ClubService.Configuration.ClubServiceProperties.ClubProperties;
import DoAn2026.ClubService.Dto.Request.ChangeRoleRequest;
import DoAn2026.ClubService.Dto.Request.InviteMemberRequest;
import DoAn2026.ClubService.Dto.Request.JoinClubRequest;
import DoAn2026.ClubService.Dto.Request.TransferLeadershipRequest;
import DoAn2026.ClubService.Dto.Response.JoinClubResponse;
import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubInvitation;
import DoAn2026.ClubService.Entity.ClubJoinRequest;
import DoAn2026.ClubService.Entity.ClubMember;
import DoAn2026.ClubService.Entity.ClubUser;
import DoAn2026.ClubService.Enums.ClubNotificationType;
import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Enums.ClubStatus;
import DoAn2026.ClubService.Enums.ClubVisibility;
import DoAn2026.ClubService.Enums.InvitationStatus;
import DoAn2026.ClubService.Enums.JoinRequestStatus;
import DoAn2026.ClubService.Enums.MembershipStatus;
import DoAn2026.ClubService.Event.ClubEventPublisher;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.ClubService.Repository.ClubInvitationRepository;
import DoAn2026.ClubService.Repository.ClubJoinRequestRepository;
import DoAn2026.ClubService.Repository.ClubMemberRepository;
import DoAn2026.ClubService.Repository.ClubRepository;
import DoAn2026.ClubService.Repository.ClubRequestRepository;
import DoAn2026.ClubService.Service.ClubPermissionService;
import DoAn2026.ClubService.Service.ClubUserCopyService;
import DoAn2026.Common.Exception.AppException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tham gia, rời, quản lý thành viên, lời mời và xóa tài khoản. MembershipWriter và ClubPermissionService
 * là bản thật (chỉ mock repository) để kiểm tra đúng quy tắc phân quyền và bộ đếm.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@SuppressWarnings("unchecked")
class ClubMembershipServicesTest {

    private static final String CLUB = "cccccccc-0000-0000-0000-000000000001";
    private static final String LEADER = "aaaaaaaa-0000-0000-0000-000000000001";
    private static final String COLLAB = "bbbbbbbb-0000-0000-0000-000000000002";
    private static final String MEMBER = "dddddddd-0000-0000-0000-000000000003";
    private static final String OUTSIDER = "ffffffff-0000-0000-0000-000000000004";
    private static final LocalDateTime NOW = TimeUtils.parse("2026-10-31T03:00:00Z");

    @Mock
    private ClubRepository clubRepository;
    @Mock
    private ClubMemberRepository memberRepository;
    @Mock
    private ClubJoinRequestRepository joinRequestRepository;
    @Mock
    private ClubInvitationRepository invitationRepository;
    @Mock
    private ClubRequestRepository requestRepository;
    @Mock
    private ClubUserCopyService userCopyService;
    @Mock
    private SocialClient socialClient;
    @Mock
    private ClubEventPublisher eventPublisher;
    @Mock
    private ClubViewAssembler viewAssembler;
    @Mock
    private PlatformTransactionManager transactionManager;
    @Mock
    private ClubEventCleanup eventCleanup;
    @Mock
    private DoAn2026.ClubService.Repository.ClubEventParticipantRepository eventParticipantRepository;

    private ClubMemberServiceImpl memberService;
    private ClubInvitationServiceImpl invitationService;
    private UserDeletionServiceImpl deletionService;
    private Club club;
    // "Bảng" club_members giả: khóa là userId
    private final Map<String, ClubMember> members = new HashMap<>();

    @BeforeEach
    void setUp() {
        ClubProperties properties = new ClubProperties();
        properties.setMaxMembersPerClub(500);
        Clock clock = Clock.fixed(TimeUtils.toInstant(NOW), ZoneOffset.UTC);
        ClubPermissionService permissionService = new ClubPermissionService(clubRepository, memberRepository);
        MembershipWriter writer = new MembershipWriter(clubRepository, memberRepository, joinRequestRepository, properties,
                eventCleanup, clock);
        memberService = new ClubMemberServiceImpl(memberRepository, joinRequestRepository, invitationRepository,
                permissionService, userCopyService, writer, viewAssembler, eventPublisher, properties, clock);
        invitationService = new ClubInvitationServiceImpl(invitationRepository, memberRepository, clubRepository,
                permissionService, userCopyService, socialClient, writer, viewAssembler, eventPublisher, properties,
                clock, transactionManager);
        deletionService = new UserDeletionServiceImpl(clubRepository, memberRepository, requestRepository,
                joinRequestRepository, invitationRepository, userCopyService, writer, eventPublisher, eventCleanup,
                new ClubLifecycle(clubRepository, memberRepository, joinRequestRepository, invitationRepository,
                        eventParticipantRepository, eventCleanup, eventPublisher), clock,
                org.mockito.Mockito.mock(DoAn2026.ClubService.Repository.ClubActivityRepository.class));

        club = Club.builder().id(CLUB).name("Hà Nội Runners").status(ClubStatus.ACTIVE)
                .visibility(ClubVisibility.PUBLIC).memberCount(3).build();
        when(clubRepository.findById(CLUB)).thenReturn(Optional.of(club));
        when(clubRepository.incrementMemberCount(eq(CLUB), anyInt())).thenReturn(1);
        put(LEADER, ClubRole.LEADER, NOW.minus(Duration.ofDays(30)));
        put(COLLAB, ClubRole.COLLABORATOR, NOW.minus(Duration.ofDays(20)));
        put(MEMBER, ClubRole.MEMBER, NOW.minus(Duration.ofDays(10)));
        when(memberRepository.findByClubIdAndUserId(eq(CLUB), any()))
                .thenAnswer(inv -> Optional.ofNullable(members.get(inv.<String>getArgument(1))));
        when(memberRepository.existsByClubIdAndUserId(eq(CLUB), any()))
                .thenAnswer(inv -> members.containsKey(inv.<String>getArgument(1)));
        when(memberRepository.saveAndFlush(any())).thenAnswer(inv -> {
            ClubMember m = inv.getArgument(0);
            m.setId(ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE));
            members.put(m.getUserId(), m);
            return m;
        });
        when(memberRepository.findUserIdsByClubId(CLUB)).thenAnswer(inv -> List.copyOf(members.keySet()));
        when(joinRequestRepository.saveAndFlush(any())).thenAnswer(inv -> {
            ClubJoinRequest r = inv.getArgument(0);
            r.setId(ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE));
            return r;
        });
        when(invitationRepository.findByClubIdAndInviteeIdAndStatus(any(), any(), any())).thenReturn(Optional.empty());
        when(userCopyService.requireAvailable(any())).thenReturn(new ClubUser());
        when(userCopyService.summaries(any())).thenReturn(Map.of());
        when(userCopyService.displayNameOf(any())).thenReturn("Bình");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ---------- Tham gia ----------

    @Test
    void join_publicClub_isMemberImmediately() {
        login(OUTSIDER);

        JoinClubResponse response = memberService.join(CLUB, new JoinClubRequest());

        assertThat(response.getStatus()).isEqualTo(MembershipStatus.MEMBER);
        assertThat(members.get(OUTSIDER).getRole()).isEqualTo(ClubRole.MEMBER);
        assertThat(club.getMemberCount()).isEqualTo(4);
        verify(clubRepository).incrementMemberCount(CLUB, 500);
    }

    @Test
    void join_privateClub_createsRequestAndNotifiesReviewers() {
        login(OUTSIDER);
        club.setVisibility(ClubVisibility.PRIVATE);
        when(memberRepository.findUserIdsByClubIdAndRoleIn(eq(CLUB), any())).thenReturn(List.of(LEADER, COLLAB));

        JoinClubResponse response = memberService.join(CLUB, new JoinClubRequest("Cho mình vào với"));

        assertThat(response.getStatus()).isEqualTo(MembershipStatus.JOIN_REQUESTED);
        assertThat(response.getJoinRequestId()).isNotNull();
        assertThat(members).doesNotContainKey(OUTSIDER);
        verify(eventPublisher).notify(club, ClubNotificationType.JOIN_REQUEST_SUBMITTED, OUTSIDER, List.of(LEADER, COLLAB));
    }

    @Test
    void join_privateClubWithPendingInvitation_acceptsInvitation() {
        login(OUTSIDER);
        club.setVisibility(ClubVisibility.PRIVATE);
        ClubInvitation invitation = invitation(OUTSIDER, NOW.plus(Duration.ofDays(3)));
        when(invitationRepository.findByClubIdAndInviteeIdAndStatus(CLUB, OUTSIDER, InvitationStatus.PENDING))
                .thenReturn(Optional.of(invitation));

        JoinClubResponse response = memberService.join(CLUB, null);

        assertThat(response.getStatus()).isEqualTo(MembershipStatus.MEMBER);
        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.ACCEPTED);
        verify(joinRequestRepository, never()).saveAndFlush(any());
    }

    @Test
    void join_clickedTwiceConcurrently_isAlreadyMemberWithoutSecondRow() {
        login(OUTSIDER);
        doThrow(new DataIntegrityViolationException("ux_club_members_club_user")).when(memberRepository).saveAndFlush(any());

        assertErrorCode(() -> memberService.join(CLUB, null), ClubErrorCode.ALREADY_CLUB_MEMBER);
        assertThat(members).doesNotContainKey(OUTSIDER);
    }

    @Test
    void join_whenAlreadyMember_isRejected() {
        login(MEMBER);

        assertErrorCode(() -> memberService.join(CLUB, null), ClubErrorCode.ALREADY_CLUB_MEMBER);
    }

    @Test
    void join_fullClub_isRejected() {
        login(OUTSIDER);
        when(clubRepository.incrementMemberCount(eq(CLUB), anyInt())).thenReturn(0);

        assertThatThrownBy(() -> memberService.join(CLUB, null))
                .isInstanceOfSatisfying(AppException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ClubErrorCode.CLUB_FULL);
                    assertThat(ex.getArgs()).containsExactly(500);
                });
        verify(memberRepository, never()).saveAndFlush(any());
    }

    // ---------- Rời, xóa, vai trò ----------

    @Test
    void leave_asLeader_isRejected() {
        login(LEADER);

        assertErrorCode(() -> memberService.leave(CLUB), ClubErrorCode.LEADER_CANNOT_LEAVE);
    }

    @Test
    void leave_asMember_deletesRowAndDecrementsCount() {
        login(MEMBER);
        ClubMember row = members.get(MEMBER);

        memberService.leave(CLUB);

        verify(memberRepository).delete(row);
        verify(clubRepository).decrementMemberCount(CLUB, 1);
        verify(eventCleanup).leaveUpcomingEvents(CLUB, MEMBER, NOW);
    }

    @Test
    void collaborator_removesMember_andNotifiesThem() {
        login(COLLAB);

        memberService.removeMember(CLUB, MEMBER);

        verify(memberRepository).delete(members.get(MEMBER));
        verify(eventPublisher).notify(club, ClubNotificationType.MEMBER_REMOVED, COLLAB, List.of(MEMBER));
    }

    @Test
    void collaborator_cannotRemoveLeaderOrAnotherCollaborator() {
        login(COLLAB);
        put(OUTSIDER, ClubRole.COLLABORATOR, NOW);

        assertErrorCode(() -> memberService.removeMember(CLUB, LEADER), ClubErrorCode.CLUB_PERMISSION_DENIED);
        assertErrorCode(() -> memberService.removeMember(CLUB, OUTSIDER), ClubErrorCode.CLUB_PERMISSION_DENIED);
        verify(memberRepository, never()).delete(any());
    }

    @Test
    void member_cannotRemoveAnyone() {
        login(MEMBER);

        assertErrorCode(() -> memberService.removeMember(CLUB, COLLAB), ClubErrorCode.CLUB_PERMISSION_DENIED);
    }

    @Test
    void changeRole_toLeader_isInvalid() {
        login(LEADER);

        assertErrorCode(() -> memberService.changeRole(CLUB, MEMBER, new ChangeRoleRequest(ClubRole.LEADER)),
                ClubErrorCode.INVALID_ROLE_CHANGE);
    }

    @Test
    void changeRole_promoteToCollaborator_notifiesWithRole() {
        login(LEADER);

        memberService.changeRole(CLUB, MEMBER, new ChangeRoleRequest(ClubRole.COLLABORATOR));

        assertThat(members.get(MEMBER).getRole()).isEqualTo(ClubRole.COLLABORATOR);
        verify(eventPublisher).notify(club, ClubNotificationType.ROLE_CHANGED, LEADER, List.of(MEMBER),
                Map.of("role", "COLLABORATOR"));
    }

    @Test
    void changeRole_byCollaborator_isDenied() {
        login(COLLAB);

        assertErrorCode(() -> memberService.changeRole(CLUB, MEMBER, new ChangeRoleRequest(ClubRole.COLLABORATOR)),
                ClubErrorCode.CLUB_PERMISSION_DENIED);
    }

    @Test
    void transferLeadership_oldLeaderBecomesCollaborator() {
        login(LEADER);

        memberService.transferLeadership(CLUB, new TransferLeadershipRequest(MEMBER));

        assertThat(members.get(LEADER).getRole()).isEqualTo(ClubRole.COLLABORATOR);
        assertThat(members.get(MEMBER).getRole()).isEqualTo(ClubRole.LEADER);
        verify(eventPublisher).notify(eq(club), eq(ClubNotificationType.LEADERSHIP_TRANSFERRED), eq(LEADER), any(),
                eq(Map.of("newLeaderName", "Bình")));
    }

    @Test
    void transferLeadership_toNonMember_isMemberNotFound() {
        login(LEADER);

        assertErrorCode(() -> memberService.transferLeadership(CLUB, new TransferLeadershipRequest(OUTSIDER)),
                ClubErrorCode.MEMBER_NOT_FOUND);
        assertThat(members.get(LEADER).getRole()).isEqualTo(ClubRole.LEADER);
    }

    // ---------- Lời mời ----------

    @Test
    void invite_nonFriend_isRejectedWithoutSaving() {
        login(MEMBER);
        when(socialClient.areFriends(MEMBER, OUTSIDER)).thenReturn(false);

        assertErrorCode(() -> invitationService.invite(CLUB, new InviteMemberRequest(OUTSIDER)), ClubErrorCode.INVITEE_NOT_FRIEND);
        verify(invitationRepository, never()).saveAndFlush(any());
    }

    @Test
    void invite_whenSocialIsDown_isSocialUnavailable() {
        login(MEMBER);
        when(socialClient.areFriends(MEMBER, OUTSIDER))
                .thenThrow(new AppException(ClubErrorCode.SOCIAL_SERVICE_UNAVAILABLE));

        assertErrorCode(() -> invitationService.invite(CLUB, new InviteMemberRequest(OUTSIDER)),
                ClubErrorCode.SOCIAL_SERVICE_UNAVAILABLE);
    }

    @Test
    void invite_friend_createsPendingInvitationForSevenDays() {
        login(MEMBER);
        when(socialClient.areFriends(MEMBER, OUTSIDER)).thenReturn(true);
        when(invitationRepository.saveAndFlush(any())).thenAnswer(inv -> {
            ClubInvitation i = inv.getArgument(0);
            i.setId(ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE));
            return i;
        });
        when(clubRepository.findAllById(any())).thenReturn(List.of(club));
        when(viewAssembler.summaries(any(), any())).thenReturn(Map.of());

        invitationService.invite(CLUB, new InviteMemberRequest(OUTSIDER));

        ArgumentCaptor<ClubInvitation> saved = ArgumentCaptor.forClass(ClubInvitation.class);
        verify(invitationRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(InvitationStatus.PENDING);
        assertThat(saved.getValue().getExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(7)));
        verify(eventPublisher).publishMemberInvited(club, saved.getValue());
    }

    @Test
    void invite_existingMember_isAlreadyMember() {
        login(MEMBER);

        assertErrorCode(() -> invitationService.invite(CLUB, new InviteMemberRequest(COLLAB)),
                ClubErrorCode.INVITEE_ALREADY_MEMBER);
        verify(socialClient, never()).areFriends(any(), any());
    }

    @Test
    void accept_expiredInvitation_isNotPendingAndMarkedExpired() {
        login(OUTSIDER);
        ClubInvitation invitation = invitation(OUTSIDER, NOW.minus(Duration.ofMinutes(1)));
        when(invitationRepository.findById(invitation.getId())).thenReturn(Optional.of(invitation));

        assertErrorCode(() -> invitationService.accept(invitation.getId()), ClubErrorCode.INVITATION_NOT_PENDING);
        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.EXPIRED);
        assertThat(members).doesNotContainKey(OUTSIDER);
    }

    @Test
    void accept_validInvitation_joinsAndCancelsOwnJoinRequest() {
        login(OUTSIDER);
        club.setVisibility(ClubVisibility.PRIVATE);
        ClubInvitation invitation = invitation(OUTSIDER, NOW.plus(Duration.ofDays(1)));
        when(invitationRepository.findById(invitation.getId())).thenReturn(Optional.of(invitation));
        ClubJoinRequest pendingRequest = ClubJoinRequest.builder().id(ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE)).clubId(CLUB).userId(OUTSIDER)
                .status(JoinRequestStatus.PENDING).createdAt(NOW).build();
        when(joinRequestRepository.findByClubIdAndUserIdAndStatus(CLUB, OUTSIDER, JoinRequestStatus.PENDING))
                .thenReturn(Optional.of(pendingRequest));

        invitationService.accept(invitation.getId());

        assertThat(members.get(OUTSIDER).getRole()).isEqualTo(ClubRole.MEMBER);
        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.ACCEPTED);
        assertThat(pendingRequest.getStatus()).isEqualTo(JoinRequestStatus.CANCELLED);
    }

    @Test
    void accept_invitationOfSomeoneElse_isNotFound() {
        login(MEMBER);
        ClubInvitation invitation = invitation(OUTSIDER, NOW.plus(Duration.ofDays(1)));
        when(invitationRepository.findById(invitation.getId())).thenReturn(Optional.of(invitation));

        assertErrorCode(() -> invitationService.accept(invitation.getId()), ClubErrorCode.INVITATION_NOT_FOUND);
    }

    // ---------- ID số đoán được: quyền theo CLB trước, rồi tìm theo (id, clubId) ----------

    @Test
    void joinRequest_idOfAnotherClub_isNotFound() {
        login(COLLAB);
        when(joinRequestRepository.findByIdAndClubId(99L, CLUB)).thenReturn(Optional.empty());

        assertErrorCode(() -> memberService.approveJoinRequest(CLUB, 99L), ClubErrorCode.JOIN_REQUEST_NOT_FOUND);
        assertErrorCode(() -> memberService.rejectJoinRequest(CLUB, 99L), ClubErrorCode.JOIN_REQUEST_NOT_FOUND);
    }

    @Test
    void joinRequest_reviewByPlainMemberOrOutsider_deniedBeforeLookup() {
        login(MEMBER);
        assertErrorCode(() -> memberService.approveJoinRequest(CLUB, 99L), ClubErrorCode.CLUB_PERMISSION_DENIED);
        login(OUTSIDER);
        assertErrorCode(() -> memberService.rejectJoinRequest(CLUB, 99L), ClubErrorCode.NOT_CLUB_MEMBER);
        verify(joinRequestRepository, never()).findByIdAndClubId(any(), any());
    }

    // Người ngoài CLB không phân biệt được lời mời có tồn tại hay không: luôn lỗi quyền, không tìm lời mời
    @Test
    void revokeInvitation_byOutsider_deniedBeforeLookup() {
        login(OUTSIDER);

        assertErrorCode(() -> invitationService.revoke(CLUB, 5L), ClubErrorCode.NOT_CLUB_MEMBER);
        verify(invitationRepository, never()).findByIdAndClubId(any(), any());
    }

    // ---------- Xóa tài khoản ----------

    @Test
    void deletedLeader_isReplacedByEarliestCollaborator() {
        when(userCopyService.onDeleted(LEADER)).thenReturn(true);
        when(memberRepository.findByUserId(LEADER)).thenReturn(List.of(members.get(LEADER)));
        ClubMember collaborator = members.get(COLLAB);
        when(memberRepository.findSuccessorCandidates(eq(CLUB), eq(LEADER), any())).thenReturn(List.of(collaborator));

        deletionService.onUserDeleted(LEADER);

        verify(memberRepository).delete(members.get(LEADER));
        assertThat(collaborator.getRole()).isEqualTo(ClubRole.LEADER);
        assertThat(club.isDeleted()).isFalse();
        verify(eventPublisher).notify(eq(club), eq(ClubNotificationType.LEADERSHIP_TRANSFERRED), isNull(), any(), anyMap());
        verify(requestRepository).cancelAllPendingOf(LEADER);
        verify(joinRequestRepository).cancelAllPendingOfUser(LEADER);
        verify(invitationRepository).revokeAllPendingOfUser(LEADER, NOW);
    }

    @Test
    void deletedLeader_withNoOneLeft_deletesClub() {
        when(userCopyService.onDeleted(LEADER)).thenReturn(true);
        when(memberRepository.findByUserId(LEADER)).thenReturn(List.of(members.get(LEADER)));
        when(memberRepository.findSuccessorCandidates(eq(CLUB), eq(LEADER), any())).thenReturn(List.of());

        deletionService.onUserDeleted(LEADER);

        assertThat(club.getStatus()).isEqualTo(ClubStatus.DELETED);
        assertThat(club.getStatusReason()).isEqualTo(UserDeletionServiceImpl.REASON_LEADER_DELETED);
        verify(joinRequestRepository).cancelAllPendingOfClub(CLUB);
        verify(invitationRepository).revokeAllPendingOfClub(CLUB, NOW);
        verify(eventCleanup).cancelOpenEvents(CLUB, NOW);
        verify(eventCleanup).leaveUnfinishedEvents(LEADER, NOW);
    }

    @Test
    void deletedMember_justLeavesTheClub() {
        when(userCopyService.onDeleted(MEMBER)).thenReturn(true);
        when(memberRepository.findByUserId(MEMBER)).thenReturn(List.of(members.get(MEMBER)));

        deletionService.onUserDeleted(MEMBER);

        verify(memberRepository).delete(members.get(MEMBER));
        verify(clubRepository).decrementMemberCount(CLUB, 1);
        verify(memberRepository, never()).findSuccessorCandidates(any(), any(), any());
    }

    private void put(String userId, ClubRole role, LocalDateTime joinedAt) {
        members.put(userId, ClubMember.builder().id(ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE)).clubId(CLUB).userId(userId).role(role)
                .joinedAt(joinedAt).roleChangedAt(joinedAt).build());
    }

    private ClubInvitation invitation(String invitee, LocalDateTime expiresAt) {
        return ClubInvitation.builder().id(ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE)).clubId(CLUB).inviterId(MEMBER).inviteeId(invitee)
                .status(InvitationStatus.PENDING).createdAt(NOW.minus(Duration.ofDays(1))).expiresAt(expiresAt).build();
    }

    private static void login(String userId) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(userId, null, List.of()));
    }

    private static void assertErrorCode(Runnable action, ClubErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(expected);
    }
}
