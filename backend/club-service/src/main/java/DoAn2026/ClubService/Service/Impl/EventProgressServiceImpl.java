package DoAn2026.ClubService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Client.RunningClient;
import DoAn2026.ClubService.Dto.Request.EventRunReviewRequest;
import DoAn2026.ClubService.Dto.Response.FlaggedEventRunResponse;
import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubEvent;
import DoAn2026.ClubService.Entity.ClubEventParticipant;
import DoAn2026.ClubService.Entity.ClubEventRun;
import DoAn2026.ClubService.Enums.ClubEventType;
import DoAn2026.ClubService.Enums.ClubNotificationType;
import DoAn2026.ClubService.Enums.ClubPermission;
import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Enums.EventRunReviewDecision;
import DoAn2026.ClubService.Event.ClubEventPublisher;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.ClubService.Mapper.ClubEventMapper;
import DoAn2026.ClubService.Repository.ClubEventParticipantRepository;
import DoAn2026.ClubService.Repository.ClubEventRepository;
import DoAn2026.ClubService.Repository.ClubEventRunRepository;
import DoAn2026.ClubService.Repository.ClubMemberRepository;
import DoAn2026.ClubService.Repository.ClubRepository;
import DoAn2026.ClubService.Service.ClubPermissionService;
import DoAn2026.ClubService.Service.ClubUserCopyService;
import DoAn2026.ClubService.Service.EventProgressService;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Enums.RunIntegrityStatus;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunCompletedPayload;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunIntegrityFlaggedPayload;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunIntegrityReviewedPayload;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.Ids;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Tiến độ sự kiện từ buổi chạy (run.completed, run.integrity-*) và xem xét buổi chạy bị gắn cờ trong sự kiện.
 * Gộp EventProgressServiceImpl, EventRunReviewService và EventRunIntegrityNotifier.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EventProgressServiceImpl implements EventProgressService {

    // Nhanh hơn 30 km/h trung bình là dữ liệu bất thường (đi xe, GPS nhảy): không tính vào bảng xếp hạng
    static final double MAX_SPEED_METERS_PER_SECOND = 30_000.0 / 3600;
    static final String REFERENCE_EVENT = "CLUB_EVENT";

    private final ClubEventParticipantRepository participantRepository;
    private final ClubEventRepository eventRepository;
    private final ClubEventRunRepository runRepository;
    private final Clock clock;
    private final ClubPermissionService permissionService;
    private final ClubUserCopyService userCopyService;
    private final RunningClient runningClient;
    private final ClubRepository clubRepository;
    private final ClubMemberRepository memberRepository;
    private final ClubEventPublisher eventPublisher;

    /**
     * Một buổi chạy có thể được cộng cho nhiều sự kiện cùng lúc (người chạy tham gia nhiều CLB). Trùng (event, run)
     * thì bỏ qua đúng sự kiện đó bằng ON CONFLICT DO NOTHING, không để exception làm rollback cả lô.
     */
    @Override
    @Transactional
    public void applyRun(RunCompletedPayload run) {
        if (!isPlausible(run)) {
            return;
        }
        List<ClubEventParticipant> participations = participantRepository.findEligibleForRunForUpdate(
                run.getUserId(), run.getStartedAt(), run.getEndedAt());
        if (participations.isEmpty()) {
            return;
        }
        Map<String, ClubEvent> events = new HashMap<>();
        eventRepository.findAllById(participations.stream().map(ClubEventParticipant::getEventId).toList())
                .forEach(e -> events.put(e.getId(), e));
        LocalDateTime now = TimeUtils.now(clock);
        // Buổi bị gắn cờ VẪN được tính như thường, chỉ lưu trạng thái để hiện cờ và báo Leader/Collaborator
        RunIntegrityStatus integrity = run.getIntegrityStatus() == null ? RunIntegrityStatus.CLEAN : run.getIntegrityStatus();
        String reasons = run.getIntegrityReasons() == null || run.getIntegrityReasons().isEmpty()
                ? null : String.join(",", run.getIntegrityReasons());
        for (ClubEventParticipant participant : participations) {
            ClubEvent event = events.get(participant.getEventId());
            // Sự kiện đang tạm dừng: buổi kết thúc từ lúc tạm dừng không được tính
            if (event.isPaused() && !run.getEndedAt().isBefore(event.getPausedAt())) {
                continue;
            }
            Integer estimated = event.getType() == ClubEventType.FASTEST_TIME
                    ? estimateSeconds(run.getDistanceMeters(), run.getDurationSeconds(), event.getTargetDistanceMeters())
                    : null;
            ClubEventRun counted = ClubEventRun.builder()
                    .eventId(event.getId())
                    .runId(run.getRunId())
                    .userId(run.getUserId())
                    .distanceMeters(run.getDistanceMeters())
                    .durationSeconds(run.getDurationSeconds())
                    .estimatedSeconds(estimated)
                    .startedAt(run.getStartedAt())
                    .endedAt(run.getEndedAt())
                    .createdAt(now)
                    .integrityStatus(integrity)
                    .integrityReasons(reasons)
                    .build();
            int inserted = runRepository.insertIgnoringDuplicate(counted.getEventId(), counted.getRunId(),
                    counted.getUserId(), counted.getDistanceMeters(), counted.getDurationSeconds(),
                    counted.getEstimatedSeconds(), counted.getStartedAt(), counted.getEndedAt(), counted.getCreatedAt(),
                    integrity.name(), reasons);
            if (inserted == 0) {
                log.debug("Run {} already counted for event {}", run.getRunId(), event.getId());
                continue;
            }
            if (counted.isCounted()) {
                countRun(participant, counted, event.getType());
            }
            if (counted.isFlagged()) {
                notifyRunFlagged(event, counted);
            }
        }
    }

    /**
     * Running gắn cờ sau khi buổi đã được tính (IMPOSSIBLE_TRAVEL đến muộn) hoặc cùng lúc kết thúc. Chỉ báo
     * Leader/Collaborator khi buổi chuyển từ CLEAN sang SUSPECTED, để run.completed + run.integrity-flagged của cùng
     * một buổi không báo hai lần. Không đổi tiến độ: buổi bị gắn cờ vẫn được tính.
     */
    @Override
    @Transactional
    public void applyIntegrityFlagged(RunIntegrityFlaggedPayload payload) {
        if (payload.getRunId() == null) {
            return;
        }
        String reasons = payload.getReasons() == null ? null : String.join(",", payload.getReasons());
        for (ClubEventRun counted : runRepository.findByRunId(payload.getRunId())) {
            counted.setIntegrityReasons(reasons);
            if (counted.getIntegrityStatus() != RunIntegrityStatus.CLEAN) {
                continue;
            }
            counted.setIntegrityStatus(RunIntegrityStatus.SUSPECTED);
            if (counted.isFlagged()) {
                eventRepository.findById(counted.getEventId()).ifPresent(e -> notifyRunFlagged(e, counted));
            }
        }
    }

    /**
     * Admin kết luận: CONFIRMED_CHEAT loại khỏi mọi bảng xếp hạng, CLEARED bỏ cờ. Tính lại tiến độ khi buổi đổi từ
     * được tính sang bị loại hoặc ngược lại.
     */
    @Override
    @Transactional
    public void applyIntegrityReviewed(RunIntegrityReviewedPayload payload) {
        if (payload.getRunId() == null || payload.getNewStatus() == null) {
            return;
        }
        for (ClubEventRun counted : runRepository.findByRunId(payload.getRunId())) {
            boolean wasCounted = counted.isCounted();
            counted.setIntegrityStatus(payload.getNewStatus());
            runRepository.save(counted);
            if (wasCounted != counted.isCounted()) {
                eventRepository.findById(counted.getEventId()).ifPresent(e -> recompute(e, counted.getUserId()));
            }
        }
    }

    @Override
    @Transactional
    public void recompute(ClubEvent event, String userId) {
        participantRepository.findByEventIdAndUserId(event.getId(), userId).ifPresent(participant -> {
            runRepository.flush();
            rebuildProgress(participant, runRepository.findByEventIdAndUserIdOrderByStartedAtDesc(event.getId(), userId),
                    event.getType());
            participantRepository.save(participant);
            log.info("Recomputed progress of user {} in event {}", userId, event.getId());
        });
    }

    /**
     * Tính lại tiến độ từ đầu với các buổi còn được tính (buổi bị loại do gian lận / Leader loại thì bỏ).
     *
     * @param runs các buổi đã ghi cho người này ở sự kiện, thứ tự bất kỳ
     */
    static void rebuildProgress(ClubEventParticipant participant, List<ClubEventRun> runs, ClubEventType type) {
        participant.setTotalDistanceMeters(0);
        participant.setTotalDurationSeconds(0);
        participant.setRunCount(0);
        participant.setBestTimeSeconds(null);
        participant.setBestTimeRunId(null);
        participant.setAchievedAt(null);
        runs.stream()
                .filter(ClubEventRun::isCounted)
                .sorted(Comparator.comparing(ClubEventRun::getStartedAt))
                .forEach(run -> countRun(participant, run, type));
    }

    /**
     * Cộng một buổi chạy vào tiến độ. Luôn cộng tổng (cả FASTEST_TIME: người dùng vẫn thấy mình đã chạy bao nhiêu).
     * DISTANCE_CHALLENGE: tổng hiện tại đạt được lúc buổi chạy muộn nhất kết thúc (buổi chạy có thể tới không theo thứ tự).
     * FASTEST_TIME: chỉ đổi thành tích khi nhanh hơn hẳn; bằng thì giữ người đạt trước.
     */
    static void countRun(ClubEventParticipant participant, ClubEventRun run, ClubEventType type) {
        participant.setTotalDistanceMeters(participant.getTotalDistanceMeters() + run.getDistanceMeters());
        participant.setTotalDurationSeconds(participant.getTotalDurationSeconds() + run.getDurationSeconds());
        participant.setRunCount(participant.getRunCount() + 1);
        if (type == ClubEventType.DISTANCE_CHALLENGE) {
            LocalDateTime achievedAt = participant.getAchievedAt();
            if (achievedAt == null || run.getEndedAt().isAfter(achievedAt)) {
                participant.setAchievedAt(run.getEndedAt());
            }
            return;
        }
        Integer estimated = run.getEstimatedSeconds();
        Integer best = participant.getBestTimeSeconds();
        if (estimated != null && (best == null || estimated < best)) {
            participant.setBestTimeSeconds(estimated);
            participant.setBestTimeRunId(run.getRunId());
            participant.setAchievedAt(run.getEndedAt());
        }
    }

    /**
     * Thời gian cho quãng đường mục tiêu, ước tính theo nhịp trung bình của cả buổi:
     * ceil(durationSeconds × target / distanceMeters). Giới hạn: Running Service chỉ gửi tổng quãng đường và tổng
     * thời gian (chưa có thời gian từng km) nên chạy đều được lợi hơn chạy nhanh đoạn đầu. Khi Running gửi thêm thời
     * gian từng km thì chỉ cần thay method này.
     *
     * @return null nếu buổi chạy ngắn hơn quãng đường mục tiêu
     */
    static Integer estimateSeconds(long distanceMeters, long durationSeconds, Integer targetDistanceMeters) {
        if (targetDistanceMeters == null || distanceMeters < targetDistanceMeters) {
            return null;
        }
        return (int) Math.ceilDiv(durationSeconds * targetDistanceMeters, distanceMeters);
    }

    // Dữ liệu hỏng hoặc bất thường: chỉ ghi processed_events (ở IdempotentEventHandler), không cộng gì
    private boolean isPlausible(RunCompletedPayload run) {
        if (run.getRunId() == null || run.getUserId() == null || run.getStartedAt() == null || run.getEndedAt() == null
                || run.getDistanceMeters() <= 0 || run.getDurationSeconds() <= 0
                || !run.getEndedAt().isAfter(run.getStartedAt())) {
            log.warn("Ignoring invalid run.completed {} (distance={}, duration={})", run.getRunId(),
                    run.getDistanceMeters(), run.getDurationSeconds());
            return false;
        }
        double speed = (double) run.getDistanceMeters() / run.getDurationSeconds();
        if (speed > MAX_SPEED_METERS_PER_SECOND) {
            log.warn("Ignoring run {} of user {}: average speed {} km/h is not plausible for running",
                    run.getRunId(), run.getUserId(), Math.round(speed * 3.6));
            return false;
        }
        return true;
    }

    // ---------- Leader/Collaborator xem xét buổi chạy bị gắn cờ trong sự kiện (trước đây EventRunReviewService) ----------

    @Transactional(readOnly = true)
    @Override
    public List<FlaggedEventRunResponse> listFlagged(String clubId, String eventId) {
        loadManagedEvent(clubId, eventId);
        List<ClubEventRun> runs = runRepository.findFlaggedOrReviewed(eventId);
        Map<String, UserSummaryResponse> users = userCopyService.summaries(
                runs.stream().map(ClubEventRun::getUserId).collect(Collectors.toSet()));
        return runs.stream().map(r -> ClubEventMapper.toFlagged(r, users.get(r.getUserId()))).toList();
    }

    @Transactional
    @Override
    public FlaggedEventRunResponse review(String clubId, String eventId, String runId, EventRunReviewRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        ClubEvent event = loadManagedEvent(clubId, eventId);
        ClubEventRun run = loadRun(eventId, runId);
        boolean wasCounted = run.isCounted();
        EventRunReviewDecision previous = run.getReviewDecision();
        String note = StringUtils.hasText(request.getNote()) ? request.getNote().trim() : null;
        run.setReviewDecision(request.getDecision());
        run.setReviewedBy(me);
        run.setReviewedAt(TimeUtils.now(clock));
        run.setReviewNote(note);
        runRepository.save(run);
        if (wasCounted != run.isCounted()) {
            recompute(event, run.getUserId());
        }
        if (request.getDecision() == EventRunReviewDecision.DISQUALIFY && previous != EventRunReviewDecision.DISQUALIFY) {
            notifyRunDisqualified(event, run, me, note);
        }
        log.info("User {} reviewed run {} in event {}: {}", me, runId, eventId, request.getDecision());
        UserSummaryResponse user = userCopyService.summaries(List.of(run.getUserId())).get(run.getUserId());
        return ClubEventMapper.toFlagged(run, user);
    }

    @Transactional(readOnly = true)
    @Override
    public JsonNode track(String clubId, String eventId, String runId) {
        loadManagedEvent(clubId, eventId);
        loadRun(eventId, runId);
        return runningClient.integrityTrack(runId);
    }

    // Chỉ người có RUN_REVIEW (Leader/Collaborator) của đúng CLB sở hữu sự kiện
    private ClubEvent loadManagedEvent(String clubId, String eventId) {
        permissionService.require(clubId, SecurityUtils.getCurrentUserId(), ClubPermission.RUN_REVIEW);
        return eventRepository.findByIdAndClubId(eventId, clubId)
                .orElseThrow(() -> new AppException(ClubErrorCode.EVENT_NOT_FOUND));
    }

    private ClubEventRun loadRun(String eventId, String runId) {
        return runRepository.findByEventIdAndRunId(eventId, runId)
                .orElseThrow(() -> new AppException(ClubErrorCode.EVENT_RUN_NOT_FOUND));
    }

    // ---------- Thông báo về buổi chạy bị gắn cờ / bị loại (trước đây EventRunIntegrityNotifier) ----------

    private void notifyRunFlagged(ClubEvent event, ClubEventRun run) {
        Club club = clubRepository.findById(event.getClubId()).orElse(null);
        if (club == null) {
            return;
        }
        List<String> managers = memberRepository.findUserIdsByClubIdAndRoleIn(club.getId(),
                ClubRole.rolesWith(ClubPermission.RUN_REVIEW));
        UserSummaryResponse runner = userCopyService.summaries(List.of(run.getUserId())).get(run.getUserId());
        eventPublisher.notify(club, ClubNotificationType.EVENT_RUN_FLAGGED, null, managers, REFERENCE_EVENT,
                event.getId().toString(), Map.of(
                        "eventName", event.getName(),
                        "runnerName", runner == null || runner.getDisplayName() == null ? "" : runner.getDisplayName(),
                        "reasons", run.getIntegrityReasons() == null ? "" : run.getIntegrityReasons()));
    }

    private void notifyRunDisqualified(ClubEvent event, ClubEventRun run, String actorId, String note) {
        Club club = clubRepository.findById(event.getClubId()).orElse(null);
        if (club == null) {
            return;
        }
        eventPublisher.notify(club, ClubNotificationType.EVENT_RUN_DISQUALIFIED, actorId, List.of(run.getUserId()),
                REFERENCE_EVENT, event.getId().toString(), Map.of(
                        "eventName", event.getName(),
                        "reason", note == null ? "" : note));
    }
}
