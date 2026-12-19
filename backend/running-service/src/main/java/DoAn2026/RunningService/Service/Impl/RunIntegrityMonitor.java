package DoAn2026.RunningService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Enums.RunIntegrityStatus;
import DoAn2026.Common.Event.EventPublisher;
import DoAn2026.Common.Event.Payload.DevicePayloads.LocationAnomalyPayload;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunIntegrityFlaggedPayload;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Utils.TransactionUtils;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.IntegrityProperties;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Entity.RunIntegrityFlag;
import DoAn2026.RunningService.Entity.RunTrackPoint;
import DoAn2026.RunningService.Enums.IntegrityReason;
import DoAn2026.RunningService.Enums.RunEventType;
import DoAn2026.RunningService.Enums.RunStatus;
import DoAn2026.RunningService.Repository.RunIntegrityFlagRepository;
import DoAn2026.RunningService.Service.Impl.IntegrityState.OpenFlag;
import DoAn2026.RunningService.Service.Impl.IntegrityState.Sample;
import DoAn2026.RunningService.Service.LockedRedisWrite;
import DoAn2026.RunningService.Service.RunRealtimePublisher;
import DoAn2026.RunningService.Utils.RunMetrics;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/**
 * Cảnh báo gian lận đường chạy: CHỈ gắn cờ. Không đổi quãng đường, calo hay việc buổi chạy được tính thành tích.
 * - Trong lúc chạy (mỗi điểm được chấp nhận): SUSTAINED_HIGH_SPEED, SPEED_HEART_RATE_MISMATCH. Trạng thái cửa sổ ở
 *   Redis (running:integrity:{runId}), không đọc database mỗi bản tin.
 * - Lúc kết thúc: FREQUENT_JUMPS, UNREALISTIC_PACE; tính quãng đường nghi ngờ và tỉ lệ.
 * - device.location-anomaly: IMPOSSIBLE_TRAVEL (device-service phát hiện).
 * Mỗi khoảng nghi ngờ một dòng run_integrity_flags (khoảng liên tiếp cùng lý do gộp một dòng). Cảnh báo realtime
 * INTEGRITY_WARNING tối đa một lần mỗi warning-cooldown cho từng lý do. Mọi method chạy trong transaction của nơi gọi.
 */
@Slf4j
@Component
class RunIntegrityMonitor {

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final RunIntegrityFlagRepository flagRepository;
    private final RunRealtimePublisher realtime;
    private final MessageTranslator translator;
    private final EventPublisher eventPublisher;
    private final RunningProperties properties;
    private final Clock clock;

    public RunIntegrityMonitor(StringRedisTemplate redis, ObjectMapper objectMapper,
                               RunIntegrityFlagRepository flagRepository, RunRealtimePublisher realtime,
                               MessageTranslator translator, EventPublisher eventPublisher,
                               RunningProperties properties, Clock clock) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.flagRepository = flagRepository;
        this.realtime = realtime;
        this.translator = translator;
        this.eventPublisher = eventPublisher;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Điểm được chấp nhận (kể cả điểm mốc đầu đoạn). Lỗi ở đây không được làm hỏng việc ghi điểm: nơi gọi bắt lỗi.
     *
     * @return true nếu sau điểm này còn khoảng nghi ngờ đang mở (điểm được lưu làm điểm mốc để admin xem lại)
     */
    public boolean onAcceptedPoint(Run run, RunTrackPoint point) {
        IntegrityProperties rules = properties.getIntegrity();
        IntegrityState state = load(run);
        Sample sample = new Sample(TimeUtils.toEpochMilli(point.getRecordedAt()), point.getCumulativeM(),
                point.getHeartRate() == null ? null : (int) point.getHeartRate(), point.getSegmentIndex());
        List<IntegrityReason> active = IntegrityRules.onSample(state, sample, run.getAge(), rules);
        for (IntegrityReason reason : active) {
            OpenFlag open = state.getOpen().get(reason.name());
            if (open == null || open.getEndAt() == 0) {
                continue;
            }
            saveOpenFlag(run, reason, open);
            addReason(run, reason);
            Double heartRate = open.getAvgHeartRate();
            warn(run, state, reason, open.avgSpeedKmh(), heartRate, TimeUtils.fromEpochMilli(open.getEndAt()));
        }
        saveLocked(run, state);
        return !active.isEmpty();
    }

    /**
     * Lúc kết thúc (trong transaction của RunSessionServiceImpl.finishBySystem): luật cả buổi, rồi tính quãng đường nghi ngờ.
     */
    public void onFinish(Run run, List<RunTrackPoint> points, Duration active) {
        IntegrityProperties rules = properties.getIntegrity();
        // Tỉ lệ JUMP theo bộ đếm của runs (tăng mỗi điểm): đúng cả khi points chỉ là điểm mốc (điểm JUMP luôn được lưu
        // nhưng điểm thường thì thưa). Buổi chưa có bộ đếm (dữ liệu cũ trong test) thì đếm trên danh sách như trước
        OpenFlag jumps = run.getPointsReceived() > 0
                ? IntegrityRules.frequentJumps(points, run.getPointsWithGps(), run.getPointsJump(), rules)
                : IntegrityRules.frequentJumps(points, rules);
        if (jumps != null) {
            long jumpCount = points.stream().filter(p -> p.getRejectReason() != null
                    && p.getRejectReason().name().equals("JUMP")).count();
            flagRepository.save(flag(run, IntegrityReason.FREQUENT_JUMPS, jumps,
                    jumpCount + " điểm bị loại do nhảy (> " + properties.getMaxSegmentSpeedKmh() + " km/h)"));
            addReason(run, IntegrityReason.FREQUENT_JUMPS);
        }
        if (IntegrityRules.unrealisticPace(run.getDistanceM(), active, rules)) {
            double speed = RunMetrics.averageSpeedKmh(run.getDistanceM(), active.toMillis() / 1000.0);
            OpenFlag whole = new OpenFlag(null, TimeUtils.toEpochMilli(run.getStartedAt()), 0,
                    TimeUtils.toEpochMilli(run.getFinishedAt()), run.getDistanceM(), speed, run.averageHeartRate() == null
                    ? null : run.averageHeartRate().doubleValue());
            flagRepository.save(flag(run, IntegrityReason.UNREALISTIC_PACE, whole,
                    "Nhịp độ trung bình " + RunMetrics.averagePace(run.getDistanceM(), active.toMillis() / 1000.0)
                            + " giây/km"));
            addReason(run, IntegrityReason.UNREALISTIC_PACE);
        }
        recomputeSuspected(run);
        TransactionUtils.runAfterCommit(() -> clear(run));
    }

    /**
     * IMPOSSIBLE_TRAVEL từ device-service. Buổi chạy đã kết thúc (event đến muộn) thì vẫn gắn cờ và phát
     * run.integrity-flagged để club-service cập nhật.
     */
    public void onLocationAnomaly(Run run, LocationAnomalyPayload anomaly) {
        LocalDateTime from = anomaly.getFromAt() != null ? anomaly.getFromAt() : anomaly.getDetectedAt();
        LocalDateTime to = anomaly.getToAt() != null ? anomaly.getToAt() : from;
        OpenFlag interval = new OpenFlag(null, TimeUtils.toEpochMilli(from), 0, Math.max(TimeUtils.toEpochMilli(from), TimeUtils.toEpochMilli(to)),
                0, anomaly.getSpeedKmh(), null);
        String detail = String.format(Locale.ROOT, "%.1f km, ~%.0f km/h: (%.5f, %.5f) -> (%.5f, %.5f)",
                anomaly.getDistanceMeters() / 1000, anomaly.getSpeedKmh(), anomaly.getFromLatitude(),
                anomaly.getFromLongitude(), anomaly.getToLatitude(), anomaly.getToLongitude());
        flagRepository.save(flag(run, IntegrityReason.IMPOSSIBLE_TRAVEL, interval, detail));
        addReason(run, IntegrityReason.IMPOSSIBLE_TRAVEL);
        if (run.getStatus().isActive()) {
            IntegrityState state = load(run);
            warn(run, state, IntegrityReason.IMPOSSIBLE_TRAVEL, anomaly.getSpeedKmh(), null, to);
            saveLocked(run, state);
        } else if (run.getStatus() == RunStatus.FINISHED) {
            recomputeSuspected(run);
            publishFlagged(run);
        }
    }

    // Có cờ thì phát run.integrity-flagged (club-service gắn cờ trong bảng xếp hạng và báo leader)
    public void publishFlagged(Run run) {
        if (run.getIntegrityStatus() != RunIntegrityStatus.SUSPECTED) {
            return;
        }
        eventPublisher.publishAfterCommit(KafkaTopics.RUN_INTEGRITY_FLAGGED, run.getUserId(),
                RunIntegrityFlaggedPayload.builder()
                        .runId(run.getId())
                        .userId(run.getUserId())
                        .reasons(run.integrityReasonList())
                        .suspectedRatio(run.getSuspectedRatio())
                        .suspectedDistanceMeters(Math.round(run.getSuspectedDistanceM()))
                        .distanceMeters(Math.round(run.getDistanceM()))
                        .counted(Boolean.TRUE.equals(run.getCounted()))
                        .flaggedAt(TimeUtils.now(clock))
                        .build());
    }

    /**
     * Quãng đường nghi ngờ = tổng quãng đường trong các khoảng nghi ngờ (khoảng chồng nhau có thể cộng trùng nên
     * chặn bằng tổng quãng đường), tỉ lệ = nghi ngờ / tổng.
     */
    public void recomputeSuspected(Run run) {
        double suspected = flagRepository.findByRunIdOrderByStartedAtAsc(run.getId()).stream()
                .mapToDouble(RunIntegrityFlag::getDistanceM).sum();
        suspected = Math.min(suspected, run.getDistanceM());
        run.setSuspectedDistanceM(suspected);
        run.setSuspectedRatio(run.getDistanceM() <= 0 ? BigDecimal.ZERO.setScale(4)
                : BigDecimal.valueOf(suspected / run.getDistanceM()).setScale(4, RoundingMode.HALF_UP));
    }

    /**
     * Ghi nhận một lý do nghi ngờ vào buổi chạy (danh sách lý do không trùng, xếp theo tên):
     * CLEAN -> SUSPECTED; đã được admin xem xét thì giữ kết luận của admin.
     */
    static void addReason(Run run, IntegrityReason reason) {
        TreeSet<String> reasons = new TreeSet<>(run.integrityReasonList());
        reasons.add(reason.name());
        run.setIntegrityReasons(String.join(",", reasons));
        if (run.getIntegrityStatus() == RunIntegrityStatus.CLEAN) {
            run.setIntegrityStatus(RunIntegrityStatus.SUSPECTED);
        }
    }

    private void warn(Run run, IntegrityState state, IntegrityReason reason, double speedKmh, Double heartRate, LocalDateTime at) {
        long now = clock.millis();
        Long last = state.getLastWarnAt().get(reason.name());
        if (last != null && now - last < properties.getIntegrity().getWarningCooldown().toMillis()) {
            return;
        }
        state.getLastWarnAt().put(reason.name(), now);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("reason", reason.name());
        data.put("speedKmh", RunMetrics.round(speedKmh, 1));
        data.put("heartRate", heartRate == null ? null : (int) Math.round(heartRate));
        data.put("at", at);
        data.put("message", translator.get("running.integrity.warning." + reason.name()));
        realtime.eventAfterCommit(run.getUserId(), RunEventType.INTEGRITY_WARNING, run.getId(), run.getStatus(), data);
        log.info("Run {} of user {} flagged {} ({} km/h)", run.getId(), run.getUserId(), reason,
                Math.round(speedKmh));
    }

    // Khoảng đang mở: lần đầu thì thêm dòng, sau đó kéo dài dòng đó (gộp khoảng liên tiếp cùng lý do)
    private void saveOpenFlag(Run run, IntegrityReason reason, OpenFlag open) {
        if (open.getFlagId() != null) {
            RunIntegrityFlag existing = flagRepository.findById(open.getFlagId()).orElse(null);
            if (existing != null) {
                existing.setEndedAt(TimeUtils.fromEpochMilli(open.getEndAt()));
                existing.setDistanceM(open.distanceM());
                existing.setAvgSpeedKmh(RunMetrics.round(open.avgSpeedKmh(), 2));
                existing.setMaxSpeedKmh(RunMetrics.round(open.getMaxSpeedKmh(), 2));
                existing.setAvgHeartRate(open.getAvgHeartRate());
                return;
            }
        }
        RunIntegrityFlag saved = flagRepository.save(flag(run, reason, open, null));
        open.setFlagId(saved.getId());
    }

    private RunIntegrityFlag flag(Run run, IntegrityReason reason, OpenFlag interval, String detail) {
        return RunIntegrityFlag.builder()
                .runId(run.getId())
                .reason(reason)
                .startedAt(TimeUtils.fromEpochMilli(interval.getStartAt()))
                .endedAt(TimeUtils.fromEpochMilli(Math.max(interval.getStartAt(), interval.getEndAt())))
                .avgSpeedKmh(RunMetrics.round(interval.avgSpeedKmh() > 0 ? interval.avgSpeedKmh()
                        : interval.getMaxSpeedKmh(), 2))
                .maxSpeedKmh(RunMetrics.round(interval.getMaxSpeedKmh(), 2))
                .avgHeartRate(interval.getAvgHeartRate())
                .distanceM(interval.distanceM())
                .detail(detail)
                .createdAt(TimeUtils.now(clock))
                .build();
    }

    private IntegrityState load(Run run) {
        try {
            String json = redis.opsForValue().get(RedisKeys.runningIntegrity(run.getId()));
            return json == null ? new IntegrityState() : objectMapper.readValue(json, IntegrityState.class);
        } catch (Exception e) {
            log.warn("Cannot read integrity state of run {}: {}", run.getId(), e.getMessage());
            return new IntegrityState();
        }
    }

    /**
     * Cửa sổ 60 giây được đọc trong khóa dòng buổi chạy (bản tin cảm biến; device.location-anomaly cũng lockById): ghi
     * ngay khi còn giữ khóa, rollback thì xóa (lần sau bắt đầu cửa sổ mới, như khi Redis lỗi). Xem LockedRedisWrite.
     */
    private void saveLocked(Run run, IntegrityState state) {
        LockedRedisWrite.write(() -> save(run, state), () -> clear(run));
    }

    private void save(Run run, IntegrityState state) {
        try {
            redis.opsForValue().set(RedisKeys.runningIntegrity(run.getId()), objectMapper.writeValueAsString(state),
                    properties.getLiveTtl());
        } catch (Exception e) {
            log.warn("Cannot store integrity state of run {}: {}", run.getId(), e.getMessage());
        }
    }

    private void clear(Run run) {
        try {
            redis.delete(RedisKeys.runningIntegrity(run.getId()));
        } catch (Exception e) {
            log.debug("Cannot clear integrity state of run {}: {}", run.getId(), e.getMessage());
        }
    }
}
