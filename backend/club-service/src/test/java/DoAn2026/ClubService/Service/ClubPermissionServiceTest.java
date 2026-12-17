package DoAn2026.ClubService.Service;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubEvent;
import DoAn2026.ClubService.Entity.ClubMember;
import DoAn2026.ClubService.Enums.ClubEventStatus;
import DoAn2026.ClubService.Enums.ClubPermission;
import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Enums.ClubStatus;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.ClubService.Repository.ClubMemberRepository;
import DoAn2026.ClubService.Repository.ClubRepository;
import DoAn2026.Common.Exception.AppException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ClubPermissionServiceTest {

    private static final String CLUB = "cccccccc-0000-0000-0000-000000000001";
    private static final String USER = "aaaaaaaa-0000-0000-0000-000000000001";
    private static final String OTHER = "bbbbbbbb-0000-0000-0000-000000000002";

    private ClubRepository clubRepository;
    private ClubMemberRepository memberRepository;
    private ClubPermissionService permissionService;
    private Club club;

    @BeforeEach
    void setUp() {
        clubRepository = mock(ClubRepository.class);
        memberRepository = mock(ClubMemberRepository.class);
        permissionService = new ClubPermissionService(clubRepository, memberRepository);
        club = Club.builder().id(CLUB).name("Hà Nội Runners").status(ClubStatus.ACTIVE).build();
        when(clubRepository.findById(CLUB)).thenReturn(Optional.of(club));
    }

    // ---------- require / requireMember ----------

    @Test
    void member_doingCollaboratorAction_isDenied() {
        memberWithRole(ClubRole.MEMBER);

        assertErrorCode(() -> permissionService.require(CLUB, USER, ClubPermission.CONTENT_MANAGE),
                ClubErrorCode.CLUB_PERMISSION_DENIED);
    }

    @Test
    void leader_doingMemberAction_isAllowed() {
        ClubMember leader = memberWithRole(ClubRole.LEADER);

        assertThat(permissionService.require(CLUB, USER, ClubPermission.CLUB_VIEW)).isSameAs(leader);
        assertThat(permissionService.require(CLUB, USER, ClubPermission.CONTENT_MANAGE)).isSameAs(leader);
    }

    @Test
    void collaborator_doingLeaderAction_isDenied() {
        memberWithRole(ClubRole.COLLABORATOR);

        assertErrorCode(() -> permissionService.require(CLUB, USER, ClubPermission.EVENT_FINISH),
                ClubErrorCode.CLUB_PERMISSION_DENIED);
    }

    @Test
    void outsider_isNotClubMember() {
        when(memberRepository.findByClubIdAndUserId(CLUB, USER)).thenReturn(Optional.empty());

        assertErrorCode(() -> permissionService.require(CLUB, USER, ClubPermission.CLUB_VIEW), ClubErrorCode.NOT_CLUB_MEMBER);
        assertErrorCode(() -> permissionService.requireMember(CLUB, USER), ClubErrorCode.NOT_CLUB_MEMBER);
    }

    @Test
    void deletedClub_isNotFound_evenForItsLeader() {
        club.markDeleted(TimeUtils.now(), null);
        memberWithRole(ClubRole.LEADER);

        assertErrorCode(() -> permissionService.require(CLUB, USER, ClubPermission.CLUB_VIEW), ClubErrorCode.CLUB_NOT_FOUND);
        assertErrorCode(() -> permissionService.requireMember(CLUB, USER), ClubErrorCode.CLUB_NOT_FOUND);
    }

    @Test
    void suspendedClub_isSuspended() {
        club.setStatus(ClubStatus.SUSPENDED);

        assertErrorCode(() -> permissionService.requireActiveClub(CLUB), ClubErrorCode.CLUB_SUSPENDED);
    }

    @Test
    void errorOrder_clubBeforeMembershipBeforePermission() {
        // CLB bị khóa thắng cả việc không là thành viên lẫn thiếu quyền
        club.setStatus(ClubStatus.SUSPENDED);
        when(memberRepository.findByClubIdAndUserId(CLUB, USER)).thenReturn(Optional.empty());
        assertErrorCode(() -> permissionService.require(CLUB, USER, ClubPermission.CLUB_DELETE), ClubErrorCode.CLUB_SUSPENDED);

        // Không là thành viên thắng thiếu quyền
        club.setStatus(ClubStatus.ACTIVE);
        assertErrorCode(() -> permissionService.require(CLUB, USER, ClubPermission.CLUB_DELETE), ClubErrorCode.NOT_CLUB_MEMBER);
    }

    @Test
    void requireMember_anyRole_returnsMembership() {
        ClubMember plain = memberWithRole(ClubRole.MEMBER);

        assertThat(permissionService.requireMember(CLUB, USER)).isSameAs(plain);
    }

    @Test
    void has_followsRolePermissions() {
        assertThat(permissionService.has(member(ClubRole.MEMBER), ClubPermission.CONTENT_MANAGE)).isFalse();
        assertThat(permissionService.has(member(ClubRole.COLLABORATOR), ClubPermission.CONTENT_MANAGE)).isTrue();
        assertThat(permissionService.has(member(ClubRole.LEADER), ClubPermission.CONTENT_MANAGE)).isTrue();
    }

    // ---------- requireCanManage (so cấp, không phải quyền) ----------

    @Test
    void canManage_onlyStrictlyHigherRole() {
        ClubMember leader = member(ClubRole.LEADER);
        ClubMember collaborator = member(ClubRole.COLLABORATOR);
        ClubMember otherCollaborator = member(ClubRole.COLLABORATOR);
        ClubMember plainMember = member(ClubRole.MEMBER);

        permissionService.requireCanManage(collaborator, plainMember);
        permissionService.requireCanManage(leader, collaborator);
        assertErrorCode(() -> permissionService.requireCanManage(collaborator, otherCollaborator),
                ClubErrorCode.CLUB_PERMISSION_DENIED);
        assertErrorCode(() -> permissionService.requireCanManage(collaborator, leader), ClubErrorCode.CLUB_PERMISSION_DENIED);
    }

    @Test
    void roleLevels_areOrdered() {
        assertThat(ClubRole.LEADER.atLeast(ClubRole.COLLABORATOR)).isTrue();
        assertThat(ClubRole.COLLABORATOR.atLeast(ClubRole.COLLABORATOR)).isTrue();
        assertThat(ClubRole.MEMBER.atLeast(ClubRole.COLLABORATOR)).isFalse();
    }

    // ---------- Sự kiện ----------

    @Test
    void canViewEvent_member_onlyPublishedOrCancelled() {
        ClubMember plain = member(ClubRole.MEMBER, USER);

        assertThat(permissionService.canViewEvent(plain, event(ClubEventStatus.PUBLISHED, OTHER))).isTrue();
        assertThat(permissionService.canViewEvent(plain, event(ClubEventStatus.CANCELLED, OTHER))).isTrue();
        assertThat(permissionService.canViewEvent(plain, event(ClubEventStatus.PENDING_APPROVAL, OTHER))).isFalse();
    }

    @Test
    void canViewEvent_collaborator_alsoOwnEventsInAnyStatus_butNotOthers() {
        ClubMember collaborator = member(ClubRole.COLLABORATOR, USER);

        assertThat(permissionService.canViewEvent(collaborator, event(ClubEventStatus.PENDING_APPROVAL, USER))).isTrue();
        assertThat(permissionService.canViewEvent(collaborator, event(ClubEventStatus.REJECTED, USER))).isTrue();
        assertThat(permissionService.canViewEvent(collaborator, event(ClubEventStatus.PENDING_APPROVAL, OTHER))).isFalse();
    }

    @Test
    void canViewEvent_leader_seesEverything() {
        ClubMember leader = member(ClubRole.LEADER, USER);

        for (ClubEventStatus status : ClubEventStatus.values()) {
            assertThat(permissionService.canViewEvent(leader, event(status, OTHER))).isTrue();
        }
    }

    @Test
    void demotedCollaborator_losesAccessToOwnPendingEvent() {
        // Đã tạo sự kiện khi còn là Collaborator, sau đó bị hạ xuống Member
        ClubMember demoted = member(ClubRole.MEMBER, USER);
        ClubEvent ownPending = event(ClubEventStatus.PENDING_APPROVAL, USER);
        ClubEvent ownPublished = event(ClubEventStatus.PUBLISHED, USER);

        assertThat(permissionService.canViewEvent(demoted, ownPending)).isFalse();
        assertErrorCode(() -> permissionService.requireCanManageEvent(demoted, ownPending), ClubErrorCode.CLUB_PERMISSION_DENIED);
        assertErrorCode(() -> permissionService.requireCanManageEvent(demoted, ownPublished), ClubErrorCode.CLUB_PERMISSION_DENIED);
    }

    @Test
    void requireCanManageEvent_leaderAny_collaboratorOwnOnly() {
        ClubMember leader = member(ClubRole.LEADER, USER);
        ClubMember collaborator = member(ClubRole.COLLABORATOR, USER);

        permissionService.requireCanManageEvent(leader, event(ClubEventStatus.PUBLISHED, OTHER));
        permissionService.requireCanManageEvent(collaborator, event(ClubEventStatus.PUBLISHED, USER));
        assertErrorCode(() -> permissionService.requireCanManageEvent(collaborator, event(ClubEventStatus.PUBLISHED, OTHER)),
                ClubErrorCode.CLUB_PERMISSION_DENIED);
    }

    /**
     * Đối chiếu với công thức cũ (so vai trò, trước khi có lớp quyền) trên mọi tổ hợp vai trò × trạng thái × người tạo:
     * chuyển sang quyền không đổi hành vi.
     */
    @Test
    void eventRules_matchLegacyRoleFormula_forEveryCombination() {
        for (ClubRole role : ClubRole.values()) {
            for (ClubEventStatus status : ClubEventStatus.values()) {
                for (String creator : new String[] {USER, OTHER}) {
                    ClubMember viewer = member(role, USER);
                    ClubEvent event = event(status, creator);
                    String combo = role + "/" + status + "/" + (creator.equals(USER) ? "own" : "other");

                    boolean legacyView = role == ClubRole.LEADER
                            || status == ClubEventStatus.PUBLISHED || status == ClubEventStatus.CANCELLED
                            || role == ClubRole.COLLABORATOR && creator.equals(USER);
                    assertThat(permissionService.canViewEvent(viewer, event)).as(combo).isEqualTo(legacyView);

                    boolean legacyManage = role == ClubRole.LEADER
                            || creator.equals(USER) && role.atLeast(ClubRole.COLLABORATOR);
                    assertThat(canManageEvent(viewer, event)).as(combo).isEqualTo(legacyManage);
                }
            }
        }
    }

    private boolean canManageEvent(ClubMember actor, ClubEvent event) {
        try {
            permissionService.requireCanManageEvent(actor, event);
            return true;
        } catch (AppException e) {
            assertThat(e.getErrorCode()).isEqualTo(ClubErrorCode.CLUB_PERMISSION_DENIED);
            return false;
        }
    }

    private ClubMember memberWithRole(ClubRole role) {
        ClubMember member = member(role);
        when(memberRepository.findByClubIdAndUserId(CLUB, USER)).thenReturn(Optional.of(member));
        return member;
    }

    private static ClubMember member(ClubRole role) {
        return member(role, UUID.randomUUID().toString());
    }

    private static ClubMember member(ClubRole role, String userId) {
        return ClubMember.builder().id(ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE)).clubId(CLUB).userId(userId).role(role).build();
    }

    private static ClubEvent event(ClubEventStatus status, String creatorId) {
        return ClubEvent.builder().id(UUID.randomUUID().toString()).clubId(CLUB).creatorId(creatorId).status(status).build();
    }

    private static void assertErrorCode(Runnable action, ClubErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(expected);
    }
}
