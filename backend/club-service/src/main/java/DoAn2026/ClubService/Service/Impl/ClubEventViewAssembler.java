package DoAn2026.ClubService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Dto.Response.AdminClubEventResponse;
import DoAn2026.ClubService.Dto.Response.ClubEventResponse;
import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubEvent;
import DoAn2026.ClubService.Enums.ClubStatus;
import DoAn2026.ClubService.Mapper.ClubEventMapper;
import DoAn2026.ClubService.Repository.ClubEventParticipantRepository;
import DoAn2026.ClubService.Repository.ClubRepository;
import DoAn2026.ClubService.Service.ClubUserCopyService;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Utils.Ids;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Dựng ClubEventResponse cho cả trang bằng 3 truy vấn IN: tên CLB, người tạo/người duyệt, và
 * các sự kiện người xem đã tham gia (không truy vấn theo từng sự kiện).
 */
@Component
@RequiredArgsConstructor
public class ClubEventViewAssembler {

    private final ClubRepository clubRepository;
    private final ClubEventParticipantRepository participantRepository;
    private final ClubUserCopyService userCopyService;
    private final Clock clock;

    public Map<String, ClubEventResponse> responses(List<ClubEvent> events, String viewerId) {
        Map<String, ClubEventResponse> result = new HashMap<>();
        if (events.isEmpty()) {
            return result;
        }
        Set<String> clubIds = new LinkedHashSet<>();
        Set<String> userIds = new LinkedHashSet<>();
        List<String> eventIds = events.stream().map(ClubEvent::getId).toList();
        for (ClubEvent event : events) {
            clubIds.add(event.getClubId());
            userIds.add(event.getCreatorId());
            if (event.getReviewedBy() != null) {
                userIds.add(event.getReviewedBy());
            }
        }
        Map<String, String> clubNames = new HashMap<>();
        for (Club club : clubRepository.findAllById(clubIds)) {
            clubNames.put(club.getId(), club.getName());
        }
        Map<String, UserSummaryResponse> users = userCopyService.summaries(userIds);
        Set<String> joined = new HashSet<>(participantRepository.findJoinedEventIds(viewerId, eventIds));
        LocalDateTime now = TimeUtils.now(clock);
        for (ClubEvent event : events) {
            result.put(event.getId(), ClubEventMapper.toResponse(event, clubNames.get(event.getClubId()), users,
                    joined.contains(event.getId()), now));
        }
        return result;
    }

    public ClubEventResponse response(ClubEvent event, String viewerId) {
        return responses(List.of(event), viewerId).get(event.getId());
    }

    // Response chung của sự kiện + trạng thái CLB (một truy vấn cho cả trang)
    public Map<String, AdminClubEventResponse> adminResponses(List<ClubEvent> events, String viewerId) {
        Map<String, AdminClubEventResponse> result = new HashMap<>();
        if (events.isEmpty()) {
            return result;
        }
        Map<String, ClubEventResponse> base = responses(events, viewerId);
        Map<String, ClubStatus> statuses = new HashMap<>();
        clubRepository.findAllById(events.stream().map(ClubEvent::getClubId).distinct().toList())
                .forEach(c -> statuses.put(c.getId(), c.getStatus()));
        for (ClubEvent event : events) {
            result.put(event.getId(), ClubEventMapper.toAdmin(base.get(event.getId()), statuses.get(event.getClubId())));
        }
        return result;
    }
}
