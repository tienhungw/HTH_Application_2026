package DoAn2026.ClubService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Dto.Response.ClubDetailResponse;
import DoAn2026.ClubService.Dto.Response.ClubSummaryResponse;
import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubMember;
import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Enums.MembershipStatus;
import DoAn2026.ClubService.Mapper.ClubMapper;
import DoAn2026.ClubService.Repository.ClubInvitationRepository;
import DoAn2026.ClubService.Repository.ClubJoinRequestRepository;
import DoAn2026.ClubService.Repository.ClubMemberRepository;
import DoAn2026.ClubService.Service.ClubUserCopyService;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Utils.Ids;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Dựng response CLB kèm quan hệ của người đang xem (myRole, myStatus). Cả trang dùng tối đa 3 truy vấn:
 * thành viên, yêu cầu tham gia đang chờ, lời mời đang chờ của người xem trong danh sách clubId của trang.
 */
@Component
@RequiredArgsConstructor
public class ClubViewAssembler {

    private final ClubMemberRepository memberRepository;
    private final ClubJoinRequestRepository joinRequestRepository;
    private final ClubInvitationRepository invitationRepository;
    private final ClubUserCopyService userCopyService;
    private final Clock clock;

    public Map<String, ClubSummaryResponse> summaries(List<Club> clubs, String me) {
        Relations relations = relationsOf(clubs.stream().map(Club::getId).toList(), me);
        Map<String, ClubSummaryResponse> result = new HashMap<>();
        for (Club club : clubs) {
            result.put(club.getId(), ClubMapper.toSummary(club, relations.roleOf(club.getId()),
                    relations.statusOf(club.getId())));
        }
        return result;
    }

    public ClubSummaryResponse summary(Club club, String me) {
        return summaries(List.of(club), me).get(club.getId());
    }

    public ClubDetailResponse detail(Club club, String me) {
        Relations relations = relationsOf(List.of(club.getId()), me);
        UserSummaryResponse leader = memberRepository.findFirstByClubIdAndRole(club.getId(), ClubRole.LEADER)
                .map(m -> userCopyService.summary(m.getUserId()))
                .orElse(null);
        return ClubMapper.toDetail(club, relations.roleOf(club.getId()), relations.statusOf(club.getId()), leader);
    }

    private Relations relationsOf(List<String> clubIds, String me) {
        Relations relations = new Relations();
        if (clubIds.isEmpty()) {
            return relations;
        }
        for (ClubMember member : memberRepository.findByUserIdAndClubIdIn(me, clubIds)) {
            relations.roles.put(member.getClubId(), member.getRole());
        }
        // Đã là thành viên của mọi CLB trong trang (ví dụ "CLB của tôi") thì không cần hai truy vấn còn lại
        List<String> others = clubIds.stream().filter(id -> !relations.roles.containsKey(id)).toList();
        if (!others.isEmpty()) {
            relations.joinRequested.addAll(joinRequestRepository.findPendingClubIds(me, others));
            relations.invited.addAll(invitationRepository.findPendingClubIds(me, others, TimeUtils.now(clock)));
        }
        return relations;
    }

    private static final class Relations {
        private final Map<String, ClubRole> roles = new HashMap<>();
        private final Set<String> joinRequested = new HashSet<>();
        private final Set<String> invited = new HashSet<>();

        ClubRole roleOf(String clubId) {
            return roles.get(clubId);
        }

        // Có lời mời thì ưu tiên INVITED: chấp nhận lời mời là vào ngay, không phải chờ duyệt
        MembershipStatus statusOf(String clubId) {
            if (roles.containsKey(clubId)) {
                return MembershipStatus.MEMBER;
            }
            if (invited.contains(clubId)) {
                return MembershipStatus.INVITED;
            }
            return joinRequested.contains(clubId) ? MembershipStatus.JOIN_REQUESTED : MembershipStatus.NONE;
        }
    }
}
