package DoAn2026.ClubService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Configuration.ClubServiceProperties.ClubProperties;
import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubInvitation;
import DoAn2026.ClubService.Entity.ClubMember;
import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Enums.JoinRequestStatus;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.ClubService.Repository.ClubJoinRequestRepository;
import DoAn2026.ClubService.Repository.ClubMemberRepository;
import DoAn2026.ClubService.Repository.ClubRepository;
import DoAn2026.Common.Exception.AppException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Mọi đường thêm/bớt thành viên (tham gia, duyệt yêu cầu, chấp nhận lời mời, đổi sang công khai, xóa tài khoản)
 * đi qua đây để giới hạn và bộ đếm member_count luôn đúng. Gọi trong transaction của nơi dùng.
 */
@Component
@RequiredArgsConstructor
public class MembershipWriter {

    private final ClubRepository clubRepository;
    private final ClubMemberRepository memberRepository;
    private final ClubJoinRequestRepository joinRequestRepository;
    private final ClubProperties properties;
    private final ClubEventCleanup eventCleanup;
    private final Clock clock;

    /**
     * Cộng member_count bằng một câu UPDATE có điều kiện (còn chỗ mới cộng) rồi mới chèn dòng:
     * hai người vào cùng lúc không vượt giới hạn; chèn lỗi thì cả transaction rollback, bộ đếm không lệch.
     */
    public ClubMember addMember(Club club, String userId, ClubRole role, LocalDateTime now) {
        if (memberRepository.existsByClubIdAndUserId(club.getId(), userId)) {
            throw new AppException(ClubErrorCode.ALREADY_CLUB_MEMBER);
        }
        int maxJoined = properties.getMaxJoinedClubsPerUser();
        if (memberRepository.countAliveMemberships(userId) >= maxJoined) {
            throw new AppException(ClubErrorCode.JOINED_CLUB_LIMIT_EXCEEDED, maxJoined);
        }
        int maxMembers = properties.getMaxMembersPerClub();
        if (clubRepository.incrementMemberCount(club.getId(), maxMembers) == 0) {
            throw new AppException(ClubErrorCode.CLUB_FULL, maxMembers);
        }
        ClubMember member;
        try {
            member = memberRepository.saveAndFlush(ClubMember.builder()
                    .clubId(club.getId())
                    .userId(userId)
                    .role(role)
                    .joinedAt(now)
                    .roleChangedAt(now)
                    .build());
        } catch (DataIntegrityViolationException e) {
            // Bấm tham gia hai lần cùng lúc: ux_club_members_club_user chặn lần thứ hai
            throw new AppException(ClubErrorCode.ALREADY_CLUB_MEMBER);
        }
        // Đồng bộ bản trong bộ nhớ để response trả đúng số (cột không được Hibernate ghi khi flush)
        club.setMemberCount(club.getMemberCount() + 1);
        return member;
    }

    // Dùng khi tự duyệt hàng loạt: kiểm tra trước để một người không đủ điều kiện không làm hỏng cả lô
    public boolean canAdd(Club club, String userId) {
        return club.getMemberCount() < properties.getMaxMembersPerClub()
                && !memberRepository.existsByClubIdAndUserId(club.getId(), userId)
                && memberRepository.countAliveMemberships(userId) < properties.getMaxJoinedClubsPerUser();
    }

    /**
     * Rời hoặc bị xóa: xóa hẳn dòng để người đó vào lại được mà không vướng unique. Đồng thời rút khỏi các sự kiện
     * chưa bắt đầu của CLB; sự kiện đang diễn ra hoặc đã kết thúc giữ nguyên thành tích.
     */
    public void removeMember(Club club, ClubMember member) {
        eventCleanup.leaveUpcomingEvents(club.getId(), member.getUserId(), TimeUtils.now(clock));
        memberRepository.delete(member);
        memberRepository.flush();
        clubRepository.decrementMemberCount(club.getId(), 1);
        club.setMemberCount(Math.max(0, club.getMemberCount() - 1));
    }

    /**
     * Chấp nhận lời mời: vào thẳng (kể cả CLB riêng tư) và hủy yêu cầu tham gia đang chờ của mình ở CLB đó.
     */
    public ClubMember acceptInvitation(ClubInvitation invitation, Club club, LocalDateTime now) {
        // Lời mời từ yêu cầu tạo CLB mang vai trò COLLABORATOR; lời mời thường là MEMBER
        ClubRole role = invitation.getRole() == null ? ClubRole.MEMBER : invitation.getRole();
        ClubMember member = addMember(club, invitation.getInviteeId(), role, now);
        invitation.accept(now);
        joinRequestRepository.findByClubIdAndUserIdAndStatus(club.getId(), invitation.getInviteeId(),
                JoinRequestStatus.PENDING).ifPresent(request -> request.cancel());
        return member;
    }
}
