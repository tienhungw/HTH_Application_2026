package DoAn2026.ClubService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Dto.Response.AdminClubEventResponse;
import DoAn2026.ClubService.Dto.Response.ClubEventResponse;
import DoAn2026.ClubService.Dto.Response.EventRunResponse;
import DoAn2026.ClubService.Dto.Response.LeaderboardEntryResponse;
import DoAn2026.ClubService.Dto.Response.LeaderboardResponse;
import DoAn2026.ClubService.Dto.Response.MyClubEventResponse;
import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubEvent;
import DoAn2026.ClubService.Entity.ClubMember;
import DoAn2026.ClubService.Enums.ClubEventPhase;
import DoAn2026.ClubService.Enums.ClubEventStatus;
import DoAn2026.ClubService.Enums.ClubEventType;
import DoAn2026.ClubService.Enums.ClubPermission;
import DoAn2026.ClubService.Enums.ClubVisibility;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.ClubService.Mapper.ClubEventMapper;
import DoAn2026.ClubService.Repository.ClubEventParticipantRepository.LeaderboardRow;
import DoAn2026.ClubService.Repository.ClubEventParticipantRepository;
import DoAn2026.ClubService.Repository.ClubEventRepository;
import DoAn2026.ClubService.Repository.ClubEventRunRepository;
import DoAn2026.ClubService.Repository.ClubEventSpecifications;
import DoAn2026.ClubService.Repository.ClubMemberRepository;
import DoAn2026.ClubService.Service.ClubEventQueryService;
import DoAn2026.ClubService.Service.ClubPermissionService;
import DoAn2026.ClubService.Service.ClubUserCopyService;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.Ids;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Sự kiện CLB, phần đọc: danh sách, chi tiết, bảng xếp hạng, buổi chạy của tôi trong một CLB; sự kiện của tôi và
 * sự kiện nổi bật (trang chủ); admin xem sự kiện của mọi CLB. Gộp MyClubEventServiceImpl,
 * AdminClubEventServiceImpl (phần xem) và các hàm đọc của ClubEventServiceImpl.
 */
@Service
@RequiredArgsConstructor
public class ClubEventQueryServiceImpl implements ClubEventQueryService {

    // "NOT IN ()" không hợp lệ trong SQL: danh sách loại trừ rỗng thay bằng một id không bao giờ tồn tại
    private static final String NO_EVENT = Ids.NIL;
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"));

    private final ClubEventRepository eventRepository;
    private final ClubEventParticipantRepository participantRepository;
    private final ClubMemberRepository memberRepository;
    private final ClubEventViewAssembler viewAssembler;
    private final Clock clock;
    private final ClubPermissionService permissionService;
    private final ClubEventRunRepository runRepository;
    private final ClubUserCopyService userCopyService;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<MyClubEventResponse> getMyEvents(ClubEventPhase phase, int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        Page<ClubEvent> events = eventRepository.findJoinedBy(me, phase == null ? "ALL" : phase.name(), TimeUtils.now(clock),
                PageRequest.of(page, size));
        Map<String, ClubEventResponse> responses = viewAssembler.responses(events.getContent(), me);
        // Thứ hạng của mình ở cả trang trong một truy vấn
        Map<String, LeaderboardRow> mine = new HashMap<>();
        if (!events.isEmpty()) {
            for (LeaderboardRow row : participantRepository.findRanksOf(me,
                    events.getContent().stream().map(ClubEvent::getId).toList())) {
                mine.put(ClubEventMapper.toId(row.getEventId()), row);
            }
        }
        return PageResponse.from(events.map(e -> ClubEventMapper.toMine(responses.get(e.getId()), mine.get(e.getId()))));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClubEventResponse> getHighlights(int limit) {
        String me = SecurityUtils.getCurrentUserId();
        LocalDateTime now = TimeUtils.now(clock);
        List<String> myClubIds = memberRepository.findByUserId(me).stream().map(ClubMember::getClubId).toList();
        List<ClubEvent> picked = new ArrayList<>();
        if (!myClubIds.isEmpty()) {
            picked.addAll(eventRepository.findHighlightsInClubs(myClubIds, now, PageRequest.of(0, limit)));
        }
        if (picked.size() < limit) {
            List<String> exclude = picked.isEmpty() ? List.of(NO_EVENT) : picked.stream().map(ClubEvent::getId).toList();
            picked.addAll(eventRepository.findPopularPublic(exclude, now, PageRequest.of(0, limit - picked.size())));
        }
        Map<String, ClubEventResponse> responses = viewAssembler.responses(picked, me);
        return picked.stream().map(e -> responses.get(e.getId())).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ClubEventResponse> browse(Boolean joined, ClubEventPhase phase, LocalDate from, LocalDate to,
                                                  String keyword, int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        LocalDateTime now = TimeUtils.now(clock);
        Specification<ClubEvent> spec = Specification.where(ClubEventSpecifications.browsableBy(me))
                .and(ClubEventSpecifications.joinedBy(joined, me))
                .and(ClubEventSpecifications.phase(phase, now))
                .and(ClubEventSpecifications.overlaps(from, to))
                .and(ClubEventSpecifications.nameKeyword(keyword))
                .and(ClubEventSpecifications.phaseOrder(now));
        Page<ClubEvent> events = eventRepository.findAll(spec, PageRequest.of(page, size));
        Map<String, ClubEventResponse> responses = viewAssembler.responses(events.getContent(), me);
        return PageResponse.from(events.map(e -> responses.get(e.getId())));
    }

    // ---------- Sự kiện trong một CLB (trước đây phần đọc của ClubEventService) ----------

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ClubEventResponse> getEvents(String clubId, ClubEventStatus status, ClubEventPhase phase,
                                                     ClubEventType type, int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        ClubMember viewer = permissionService.require(clubId, me, ClubPermission.CLUB_VIEW);
        LocalDateTime now = TimeUtils.now(clock);
        Specification<ClubEvent> spec = Specification.where(ClubEventSpecifications.club(clubId))
                .and(ClubEventSpecifications.visibleTo(viewer.getRole(), me))
                .and(ClubEventSpecifications.status(status))
                .and(ClubEventSpecifications.type(type))
                .and(ClubEventSpecifications.phase(phase, now))
                .and(ClubEventSpecifications.phaseOrder(now));
        Page<ClubEvent> events = eventRepository.findAll(spec, PageRequest.of(page, size));
        Map<String, ClubEventResponse> responses = viewAssembler.responses(events.getContent(), me);
        return PageResponse.from(events.map(e -> responses.get(e.getId())));
    }

    @Override
    @Transactional(readOnly = true)
    public ClubEventResponse getEvent(String clubId, String eventId) {
        String me = SecurityUtils.getCurrentUserId();
        return viewAssembler.response(loadForViewer(clubId, eventId, me), me);
    }

    /**
     * Thứ hạng tính trong SQL (RANK() OVER) để cùng thành tích thì cùng hạng; dòng của mình lấy bằng truy vấn riêng
     * nên vẫn đúng khi mình không nằm trong trang đang xem.
     */
    @Override
    @Transactional(readOnly = true)
    public LeaderboardResponse getLeaderboard(String clubId, String eventId, int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        ClubEvent event = loadForViewer(clubId, eventId, me);
        PageRequest pageable = PageRequest.of(page, size);
        Page<LeaderboardRow> rows = event.getType() == ClubEventType.FASTEST_TIME
                ? participantRepository.findFastestLeaderboard(eventId, pageable)
                : participantRepository.findDistanceLeaderboard(eventId, pageable);
        List<LeaderboardRow> mine = participantRepository.findRanksOf(me, List.of(eventId));

        Set<String> userIds = new LinkedHashSet<>();
        rows.getContent().forEach(r -> userIds.add(ClubEventMapper.toId(r.getUserId())));
        userIds.add(me);
        Map<String, UserSummaryResponse> users = userCopyService.summaries(userIds);
        // Cờ nghi gian lận: vẫn xếp hạng như thường, chỉ thêm flagged + lý do (buổi CONFIRMED_CHEAT/bị loại đã ra khỏi tổng)
        Map<String, List<String>> flags = new HashMap<>();
        runRepository.findFlaggedOf(eventId, userIds).forEach(r -> {
            List<String> reasons = flags.computeIfAbsent(r.getUserId(), k -> new ArrayList<>());
            r.integrityReasonList().stream().filter(reason -> !reasons.contains(reason)).forEach(reasons::add);
        });
        PageResponse<LeaderboardEntryResponse> entries = PageResponse.from(rows.map(r ->
                withFlags(ClubEventMapper.toEntry(r, users), flags)));

        return LeaderboardResponse.builder()
                .eventId(eventId)
                .type(event.getType())
                .targetDistanceMeters(event.getTargetDistanceMeters())
                .phase(event.phase(TimeUtils.now(clock)))
                .participantCount(event.getParticipantCount())
                .entries(entries)
                .me(mine.isEmpty() ? null : withFlags(ClubEventMapper.toEntry(mine.get(0), users), flags))
                .build();
    }

    private static LeaderboardEntryResponse withFlags(LeaderboardEntryResponse entry, Map<String, List<String>> flags) {
        List<String> reasons = entry.getUser() == null ? null : flags.get(entry.getUser().getUserId());
        entry.setFlagged(reasons != null);
        entry.setFlagReasons(reasons == null ? List.of() : reasons);
        return entry;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EventRunResponse> getMyRuns(String clubId, String eventId) {
        String me = SecurityUtils.getCurrentUserId();
        ClubMember viewer = permissionService.require(clubId, me, ClubPermission.EVENT_PARTICIPATE);
        loadVisible(clubId, eventId, viewer);
        return runRepository.findByEventIdAndUserIdOrderByStartedAtDesc(eventId, me).stream()
                .map(ClubEventMapper::toRun)
                .toList();
    }

    // ---------- Admin hệ thống xem sự kiện của mọi CLB (trước đây AdminClubEventService) ----------

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminClubEventResponse> searchForAdmin(ClubEventStatus status, ClubEventType type, ClubEventPhase phase,
                                                              String clubId, String keyword, int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        Specification<ClubEvent> spec = Specification.where(ClubEventSpecifications.clubOptional(clubId))
                .and(ClubEventSpecifications.status(status))
                .and(ClubEventSpecifications.type(type))
                .and(ClubEventSpecifications.phase(phase, TimeUtils.now(clock)))
                .and(ClubEventSpecifications.nameKeyword(keyword));
        Page<ClubEvent> events = eventRepository.findAll(spec, PageRequest.of(page, size, NEWEST_FIRST));
        Map<String, AdminClubEventResponse> responses = viewAssembler.adminResponses(events.getContent(), me);
        return PageResponse.from(events.map(e -> responses.get(e.getId())));
    }

    /**
     * Xem sự kiện / bảng xếp hạng: thành viên theo luật EventVisibility; người ngoài chỉ xem được sự kiện đã đăng
     * (hoặc đã hủy) của CLB công khai. CLB riêng tư vẫn trả NOT_CLUB_MEMBER để app chuyển sang trang CLB xin tham gia.
     */
    private ClubEvent loadForViewer(String clubId, String eventId, String me) {
        Club club = permissionService.requireActiveClub(clubId);
        Optional<ClubMember> member = permissionService.findMembership(clubId, me);
        if (member.isPresent()) {
            return loadVisible(clubId, eventId, member.get());
        }
        if (club.getVisibility() != ClubVisibility.PUBLIC) {
            throw new AppException(ClubErrorCode.NOT_CLUB_MEMBER);
        }
        return eventRepository.findByIdAndClubId(eventId, clubId)
                .filter(e -> e.getStatus() == ClubEventStatus.PUBLISHED || e.getStatus() == ClubEventStatus.CANCELLED)
                .orElseThrow(() -> new AppException(ClubErrorCode.EVENT_NOT_FOUND));
    }

    private ClubEvent loadVisible(String clubId, String eventId, ClubMember viewer) {
        return EventVisibility.loadVisible(eventRepository, permissionService, clubId, eventId, viewer);
    }
}
