package DoAn2026.ClubService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubMember;
import DoAn2026.ClubService.Enums.ClubNotificationType;
import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Event.ClubEventPublisher;
import DoAn2026.ClubService.Repository.ClubActivityRepository;
import DoAn2026.ClubService.Repository.ClubInvitationRepository;
import DoAn2026.ClubService.Repository.ClubJoinRequestRepository;
import DoAn2026.ClubService.Repository.ClubMemberRepository;
import DoAn2026.ClubService.Repository.ClubRepository;
import DoAn2026.ClubService.Repository.ClubRequestRepository;
import DoAn2026.ClubService.Service.ClubUserCopyService;
import DoAn2026.ClubService.Service.UserDeletionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserDeletionServiceImpl implements UserDeletionService {

    static final String REASON_LEADER_DELETED = "LEADER_ACCOUNT_DELETED";

    private final ClubRepository clubRepository;
    private final ClubMemberRepository memberRepository;
    private final ClubRequestRepository requestRepository;
    private final ClubJoinRequestRepository joinRequestRepository;
    private final ClubInvitationRepository invitationRepository;
    private final ClubUserCopyService userCopyService;
    private final MembershipWriter membershipWriter;
    private final ClubEventPublisher eventPublisher;
    private final ClubEventCleanup eventCleanup;
    private final ClubLifecycle clubLifecycle;
    private final Clock clock;
    private final ClubActivityRepository activityRepository;

    /**
     * CLB người đó làm Leader được giao cho Collaborator vào sớm nhất (không có thì Member vào sớm nhất);
     * không còn ai thì CLB bị xóa (hủy cả sự kiện đang mở). Rời mọi CLB còn lại, bỏ khỏi sự kiện chưa kết thúc,
     * hủy yêu cầu và lời mời đang chờ.
     */
    @Override
    @Transactional
    public void onUserDeleted(String userId) {
        if (!userCopyService.onDeleted(userId)) {
            // Chưa từng có bản sao: người này chưa tham gia gì ở Club
            return;
        }
        LocalDateTime now = TimeUtils.now(clock);
        // Trước khi rời CLB: bỏ khỏi mọi sự kiện chưa kết thúc (rời CLB chỉ bỏ sự kiện chưa bắt đầu)
        eventCleanup.leaveUnfinishedEvents(userId, now);
        for (ClubMember membership : memberRepository.findByUserId(userId)) {
            Club club = clubRepository.findById(membership.getClubId()).orElse(null);
            if (club == null) {
                continue;
            }
            if (membership.isLeader() && !club.isDeleted()) {
                handOverLeadership(club, membership, now);
            } else {
                membershipWriter.removeMember(club, membership);
            }
        }
        int requests = requestRepository.cancelAllPendingOf(userId);
        int joinRequests = joinRequestRepository.cancelAllPendingOfUser(userId);
        int invitations = invitationRepository.revokeAllPendingOfUser(userId, now);
        // Buổi chạy đã chia sẻ lên CLB là dữ liệu cá nhân: xóa theo tài khoản
        activityRepository.deleteAllOfUser(userId);
        log.info("Club data of deleted user {} cleaned up ({} club requests, {} join requests, {} invitations)",
                userId, requests, joinRequests, invitations);
    }

    /**
     * Xóa dòng của Leader cũ và flush trước khi nâng người kế nhiệm: ux_club_members_one_leader
     * không cho hai Leader cùng tồn tại dù chỉ trong một câu lệnh.
     */
    private void handOverLeadership(Club club, ClubMember leader, LocalDateTime now) {
        List<ClubMember> candidates = memberRepository.findSuccessorCandidates(club.getId(), leader.getUserId(),
                PageRequest.of(0, 1));
        membershipWriter.removeMember(club, leader);
        if (candidates.isEmpty()) {
            // Không còn thành viên nào nên thông báo CLUB_DELETED không có người nhận
            clubLifecycle.deleteClub(club, null, REASON_LEADER_DELETED, now);
            log.info("Club {} deleted: its leader deleted the account and no active member could take over", club.getId());
            return;
        }
        ClubMember successor = candidates.get(0);
        successor.changeRole(ClubRole.LEADER, now);
        memberRepository.flush();
        eventPublisher.notify(club, ClubNotificationType.LEADERSHIP_TRANSFERRED, null,
                memberRepository.findUserIdsByClubId(club.getId()),
                Map.of("newLeaderName", userCopyService.displayNameOf(successor.getUserId())));
    }
}
