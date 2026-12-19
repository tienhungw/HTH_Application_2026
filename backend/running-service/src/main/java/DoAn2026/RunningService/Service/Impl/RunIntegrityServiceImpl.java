package DoAn2026.RunningService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Enums.RunIntegrityStatus;
import DoAn2026.Common.Event.EventPublisher;
import DoAn2026.Common.Event.Payload.DevicePayloads.LocationAnomalyPayload;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunIntegrityReviewedPayload;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.RunningService.Client.DeviceClient;
import DoAn2026.RunningService.Dto.Request.IntegrityReviewRequest;
import DoAn2026.RunningService.Dto.Response.AdminFlaggedRunResponse;
import DoAn2026.RunningService.Dto.Response.RunIntegrityFlagResponse;
import DoAn2026.RunningService.Dto.Response.RunIntegrityTrackResponse;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Entity.RunIntegrityFlag;
import DoAn2026.RunningService.Entity.RunTrackPoint;
import DoAn2026.RunningService.Enums.IntegrityDecision;
import DoAn2026.RunningService.Enums.IntegrityReason;
import DoAn2026.RunningService.Enums.RunStatus;
import DoAn2026.RunningService.Exception.RunningErrorCode;
import DoAn2026.RunningService.Repository.RunIntegrityFlagRepository;
import DoAn2026.RunningService.Repository.RunRepository;
import DoAn2026.RunningService.Service.RunIntegrityService;
import DoAn2026.RunningService.Utils.GeoJsonUtils;
import DoAn2026.RunningService.Utils.RunMetrics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Chống gian lận (gộp RunIntegrityReviewService và phần gọi RunIntegrityMonitor). Phát hiện ủy quyền cho
 * RunIntegrityMonitor (package-private, luật ở IntegrityRules).
 *
 * Admin xem xét buổi chạy bị gắn cờ. Chỉ CONFIRMED_CHEAT mới loại buổi chạy khỏi xếp hạng, tổng quãng đường và thống
 * kê; CLEARED bỏ cờ ở mọi nơi. Phát run.integrity-reviewed (previousStatus -> newStatus) để club/user/social cập nhật.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RunIntegrityServiceImpl implements RunIntegrityService {

    // Lịch sử thiết bị quanh buổi chạy: ±1 giờ
    private static final Duration ANOMALY_MARGIN = Duration.ofHours(1);

    private final RunRepository runRepository;
    private final RunIntegrityFlagRepository flagRepository;
    private final DeviceClient deviceClient;
    private final EventPublisher eventPublisher;
    private final Clock clock;
    private final RunIntegrityMonitor monitor;

    /**
     * Mới nhất trước. status mặc định SUSPECTED; reason lọc theo mã lý do; from/to theo thời điểm bắt đầu chạy.
     */
    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminFlaggedRunResponse> searchFlagged(RunIntegrityStatus status, LocalDateTime from, LocalDateTime to,
                                                              IntegrityReason reason, int page, int size) {
        RunIntegrityStatus filter = status == null ? RunIntegrityStatus.SUSPECTED : status;
        Specification<Run> spec = (root, query, cb) -> {
            var predicate = cb.equal(root.get("integrityStatus"), filter);
            if (from != null) {
                predicate = cb.and(predicate, cb.greaterThanOrEqualTo(root.get("startedAt"), from));
            }
            if (to != null) {
                predicate = cb.and(predicate, cb.lessThanOrEqualTo(root.get("startedAt"), to));
            }
            if (reason != null) {
                // Mã lý do không có mã nào là chuỗi con của mã khác nên LIKE là đủ
                predicate = cb.and(predicate, cb.like(root.get("integrityReasons"), "%" + reason.name() + "%"));
            }
            return predicate;
        };
        return PageResponse.from(runRepository.findAll(spec,
                        PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "startedAt")))
                .map(RunIntegrityServiceImpl::toFlagged));
    }

    // Chi tiết cho admin: đường chạy, các khoảng nghi ngờ, lịch sử bất thường của thiết bị quanh buổi chạy
    @Override
    @Transactional(readOnly = true)
    public RunIntegrityTrackResponse adminDetail(String runId) {
        Run run = load(runId);
        RunIntegrityTrackResponse response = track(run);
        LocalDateTime end = run.getFinishedAt() != null ? run.getFinishedAt() : TimeUtils.now(clock);
        response.setDeviceAnomalies(deviceClient.findAnomalies(run.getDeviceId(),
                run.getStartedAt().minus(ANOMALY_MARGIN), end.plus(ANOMALY_MARGIN)));
        return response;
    }

    // Cho leader CLB qua API nội bộ: club-service đã kiểm tra quyền trong phạm vi sự kiện của CLB
    @Override
    @Transactional(readOnly = true)
    public RunIntegrityTrackResponse internalTrack(String runId) {
        return track(load(runId));
    }

    @Override
    @Transactional
    public RunIntegrityTrackResponse review(String runId, IntegrityReviewRequest request) {
        Run run = runRepository.lockById(runId).orElseThrow(() -> new AppException(RunningErrorCode.RUN_NOT_FOUND));
        if (run.getStatus() != RunStatus.FINISHED || run.getIntegrityStatus() == RunIntegrityStatus.CLEAN) {
            throw new AppException(RunningErrorCode.RUN_NOT_REVIEWABLE);
        }
        RunIntegrityStatus previous = run.getIntegrityStatus();
        RunIntegrityStatus next = request.getDecision() == IntegrityDecision.CONFIRMED_CHEAT
                ? RunIntegrityStatus.CONFIRMED_CHEAT
                : RunIntegrityStatus.CLEARED;
        String adminId = SecurityUtils.getCurrentUserId();
        LocalDateTime now = TimeUtils.now(clock);
        run.setIntegrityStatus(next);
        run.setReviewedBy(adminId);
        run.setReviewedAt(now);
        run.setReviewNote(StringUtils.hasText(request.getNote()) ? request.getNote().trim() : null);
        runRepository.save(run);
        // Kết luận không đổi (admin sửa ghi chú): không phát lại để consumer không cộng/trừ hai lần
        if (previous != next) {
            eventPublisher.publishAfterCommit(KafkaTopics.RUN_INTEGRITY_REVIEWED, run.getUserId(),
                    RunIntegrityReviewedPayload.builder()
                            .runId(run.getId())
                            .userId(run.getUserId())
                            .previousStatus(previous)
                            .newStatus(next)
                            .counted(Boolean.TRUE.equals(run.getCounted()))
                            .distanceMeters(Math.round(run.getDistanceM()))
                            .reasons(run.integrityReasonList())
                            .reviewedBy(adminId)
                            .note(run.getReviewNote())
                            .reviewedAt(now)
                            .build());
        }
        log.info("Admin {} reviewed run {}: {} -> {}", adminId, runId, previous, next);
        return track(run);
    }

    private Run load(String runId) {
        return runRepository.findById(runId).orElseThrow(() -> new AppException(RunningErrorCode.RUN_NOT_FOUND));
    }

    private RunIntegrityTrackResponse track(Run run) {
        LocalDateTime end = run.getFinishedAt() != null ? run.getFinishedAt() : TimeUtils.now(clock);
        double active = run.activeDuration(end).toMillis() / 1000.0;
        List<RunIntegrityFlag> flags = flagRepository.findByRunIdOrderByStartedAtAsc(run.getId());
        return RunIntegrityTrackResponse.builder()
                .runId(run.getId())
                .userId(run.getUserId())
                .deviceId(run.getDeviceId())
                .status(run.getStatus())
                .counted(Boolean.TRUE.equals(run.getCounted()))
                .startedAt(run.getStartedAt())
                .finishedAt(run.getFinishedAt())
                .distanceMeters(RunMetrics.round(run.getDistanceM(), 1))
                .activeDurationSeconds((long) active)
                .averageSpeedKmh(RunMetrics.averageSpeedKmh(run.getDistanceM(), active))
                .averageHeartRate(run.averageHeartRate())
                .integrityStatus(run.getIntegrityStatus())
                .integrityReasons(run.integrityReasonList())
                .suspectedDistanceMeters(RunMetrics.round(run.getSuspectedDistanceM(), 1))
                .suspectedRatio(run.getSuspectedRatio())
                .reviewedBy(run.getReviewedBy())
                .reviewedAt(run.getReviewedAt())
                .reviewNote(run.getReviewNote())
                .trackGeometry(GeoJsonUtils.toGeoJson(run.getTrackGeom()))
                .routeGeometry(GeoJsonUtils.toGeoJson(run.getRouteGeom()))
                .flags(flags.stream().map(RunIntegrityServiceImpl::toFlag).toList())
                .deviceAnomalies(List.of())
                .build();
    }

    static RunIntegrityFlagResponse toFlag(RunIntegrityFlag flag) {
        return RunIntegrityFlagResponse.builder()
                .reason(flag.getReason())
                .startedAt(flag.getStartedAt())
                .endedAt(flag.getEndedAt())
                .avgSpeedKmh(flag.getAvgSpeedKmh())
                .maxSpeedKmh(flag.getMaxSpeedKmh())
                .avgHeartRate(flag.getAvgHeartRate())
                .distanceMeters(RunMetrics.round(flag.getDistanceM(), 1))
                .detail(flag.getDetail())
                .build();
    }

    static AdminFlaggedRunResponse toFlagged(Run run) {
        return AdminFlaggedRunResponse.builder()
                .runId(run.getId())
                .userId(run.getUserId())
                .status(run.getStatus())
                .counted(Boolean.TRUE.equals(run.getCounted()))
                .startedAt(run.getStartedAt())
                .finishedAt(run.getFinishedAt())
                .distanceMeters(RunMetrics.round(run.getDistanceM(), 1))
                .integrityStatus(run.getIntegrityStatus())
                .integrityReasons(run.integrityReasonList())
                .suspectedDistanceMeters(RunMetrics.round(run.getSuspectedDistanceM(), 1))
                .suspectedRatio(run.getSuspectedRatio())
                .reviewedBy(run.getReviewedBy())
                .reviewedAt(run.getReviewedAt())
                .build();
    }

    // ---------- Phát hiện: ủy quyền cho RunIntegrityMonitor ----------

    @Override
    public boolean onAcceptedPoint(Run run, RunTrackPoint point) {
        return monitor.onAcceptedPoint(run, point);
    }

    @Override
    public void onFinish(Run run, List<RunTrackPoint> points, Duration active) {
        monitor.onFinish(run, points, active);
    }

    @Override
    public void onLocationAnomaly(Run run, LocationAnomalyPayload anomaly) {
        monitor.onLocationAnomaly(run, anomaly);
    }

    @Override
    public void publishFlagged(Run run) {
        monitor.publishFlagged(run);
    }
}
