package DoAn2026.RunningService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Enums.DeviceConnectionStatus;
import DoAn2026.Common.Event.EventPublisher;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunCompletedPayload;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.Common.Utils.TransactionUtils;
import DoAn2026.RunningService.Client.DeviceClient.UserDevice;
import DoAn2026.RunningService.Client.DeviceClient;
import DoAn2026.RunningService.Client.DeviceSessionReleaser;
import DoAn2026.RunningService.Client.RouteClient.RouteInfo;
import DoAn2026.RunningService.Client.RouteClient;
import DoAn2026.RunningService.Client.UserClient.BodyMetrics;
import DoAn2026.RunningService.Client.UserClient;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.HeartRateProperties;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import DoAn2026.RunningService.Dto.Request.StartRunRequest;
import DoAn2026.RunningService.Dto.Response.LatLng;
import DoAn2026.RunningService.Dto.Response.RunSessionResponse;
import DoAn2026.RunningService.Dto.Response.RunSummaryResponse;
import DoAn2026.RunningService.Dto.Response.SplitResponse;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Entity.RunHeartRateSeries;
import DoAn2026.RunningService.Entity.RunSplit;
import DoAn2026.RunningService.Entity.RunStatusLog;
import DoAn2026.RunningService.Entity.RunTrackPoint;
import DoAn2026.RunningService.Enums.FinishReason;
import DoAn2026.RunningService.Enums.RouteType;
import DoAn2026.RunningService.Enums.RunEventType;
import DoAn2026.RunningService.Enums.RunStatus;
import DoAn2026.RunningService.Enums.TrackSource;
import DoAn2026.RunningService.Exception.RunningErrorCode;
import DoAn2026.RunningService.Mapper.RunMapper;
import DoAn2026.RunningService.Repository.RunHeartRateSeriesRepository;
import DoAn2026.RunningService.Repository.RunRepository;
import DoAn2026.RunningService.Repository.RunSplitRepository;
import DoAn2026.RunningService.Repository.RunStatusLogRepository;
import DoAn2026.RunningService.Repository.RunTrackPointRepository;
import DoAn2026.RunningService.Repository.SosRecordRepository;
import DoAn2026.RunningService.Service.LiveRunState;
import DoAn2026.RunningService.Service.LiveRunStore;
import DoAn2026.RunningService.Service.RunIntegrityService;
import DoAn2026.RunningService.Service.RunRealtimePublisher;
import DoAn2026.RunningService.Service.RunSafetyService;
import DoAn2026.RunningService.Service.RunSessionService;
import DoAn2026.RunningService.Service.TrackBuffer;
import DoAn2026.RunningService.Service.TrackSample;
import DoAn2026.RunningService.Utils.GeoJsonUtils;
import DoAn2026.RunningService.Utils.HeartRateSeriesBuilder;
import DoAn2026.RunningService.Utils.RunMetrics;
import DoAn2026.RunningService.Utils.SplitCalculator;
import DoAn2026.RunningService.Utils.TrackGeometry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.locationtech.jts.geom.LineString;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Function;

@Slf4j
@Service
@RequiredArgsConstructor
public class RunSessionServiceImpl implements RunSessionService {

    private static final BigDecimal MIN_WEIGHT = BigDecimal.valueOf(20);
    private static final BigDecimal MAX_WEIGHT = BigDecimal.valueOf(300);
    // Mã bệnh lý bên User (bảng medical_conditions)
    static final String HEART_CONDITION_CODE = "HEART";
    private static final int MIN_THRESHOLD = 100;
    private static final int MAX_THRESHOLD = 220;

    private final RunRepository runRepository;
    private final RunTrackPointRepository pointRepository;
    private final DeviceClient deviceClient;
    private final DeviceSessionReleaser deviceSessions;
    private final UserClient userClient;
    private final RouteClient routeClient;
    private final LiveRunStore liveStore;
    private final RunSafetyService safetyService;
    private final RunRealtimePublisher realtime;
    private final RunningProperties properties;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;
    private final RunSplitRepository splitRepository;
    private final RunStatusLogRepository statusLogRepository;
    private final SosRecordRepository sosRepository;
    private final RunIntegrityService integrityService;
    private final EventPublisher eventPublisher;
    private final TrackBuffer trackBuffer;
    private final RunHeartRateSeriesRepository seriesRepository;

    /**
     * Gọi Device, User, Route trước transaction (không giữ kết nối database khi chờ HTTP); unique index
     * ux_runs_one_active chặn hai lần bấm "bắt đầu" cùng lúc.
     */
    /**
     * Thứ tự kiểm tra: 7003 đang có buổi chạy -> 7005 chưa ghép thiết bị -> 7006 thiết bị offline ->
     * 7014 thiết bị dùng chung đang được tài khoản khác giữ -> 7007 thiếu cân nặng -> 7008 tuyến không dùng được.
     * Qua hết mới giữ thiết bị ở Device Service (nguyên tử; hai tài khoản bắt đầu cùng lúc thì người sau nhận 7014),
     * rồi lưu buổi chạy. Lưu thất bại thì trả thiết bị ngay.
     */
    @Override
    public RunSessionResponse start(String userId, StartRunRequest request) {
        if (runRepository.existsByUserIdAndStatusIn(userId, RunRepository.ACTIVE)) {
            throw new AppException(RunningErrorCode.RUN_ALREADY_ACTIVE);
        }
        UserDevice device = deviceClient.findUserDevice(userId);
        if (!device.isPaired() || device.getDeviceId() == null) {
            throw new AppException(RunningErrorCode.DEVICE_NOT_PAIRED);
        }
        if (device.getConnectionStatus() != DeviceConnectionStatus.ONLINE) {
            throw new AppException(RunningErrorCode.DEVICE_OFFLINE);
        }
        if (device.isInUseByAnotherAccount()) {
            throw new AppException(RunningErrorCode.DEVICE_IN_USE_BY_ANOTHER_ACCOUNT);
        }
        BodyMetrics body = userClient.bodyMetrics(userId);
        BigDecimal weight = body.getWeightKg().setScale(1, RoundingMode.HALF_UP);
        if (weight.compareTo(MIN_WEIGHT) < 0 || weight.compareTo(MAX_WEIGHT) > 0) {
            throw new AppException(RunningErrorCode.BODY_METRICS_REQUIRED);
        }
        RouteInfo route = routeClient.getRoute(request.getRouteId());
        LineString routeGeom = GeoJsonUtils.toLineString(route.getGeometry());
        RouteType routeType = parseRouteType(route.getRouteType());
        if (routeGeom == null || route.getEndPoint() == null || route.getDistanceM() < 1 || routeType == null
                || route.getRequestId() == null) {
            log.warn("Route {} has no usable geometry", request.getRouteId());
            throw new AppException(RunningErrorCode.ROUTE_NOT_FOUND);
        }

        String runId = Ids.newId();
        deviceClient.acquireSession(device.getDeviceId(), userId, runId);

        LocalDateTime now = TimeUtils.now(clock);
        Run run = Run.builder()
                .id(runId)
                .userId(userId)
                .deviceId(device.getDeviceId())
                .routeId(request.getRouteId())
                .routeRequestId(route.getRequestId())
                .routeType(routeType)
                .routeDistanceM((int) Math.round(route.getDistanceM()))
                .routeGeom(routeGeom)
                .routeEndLat(route.getEndPoint().getLat())
                .routeEndLng(route.getEndPoint().getLng())
                .weightKg(weight)
                .age(body.getAge() == null ? null : body.getAge().shortValue())
                .hasHeartCondition(hasHeartCondition(body))
                .hrAlertThreshold(heartRateThreshold(body, properties.getHeartRate()))
                .status(RunStatus.RUNNING)
                .startedAt(now)
                .lastResumedAt(now)
                .build();
        try {
            transactionTemplate.executeWithoutResult(tx -> {
                runRepository.saveAndFlush(run);
                logTransition(run, null, "START", now);
                // Trạng thái ban đầu ghi trước commit: bản tin đầu tiên (đến ngay sau commit) đọc được nó, không bị
                // lần ghi muộn của trạng thái rỗng đè mất điểm mốc
                liveStore.saveInTransaction(liveStore.initial(run));
                TransactionUtils.runAfterCommit(() -> {
                    liveStore.setActive(userId, run.getId());
                    routeClient.recordSelection(run.getRouteId(), run.getId(), userId);
                });
            });
        } catch (DataIntegrityViolationException e) {
            deviceSessions.releaseNow(device.getDeviceId(), runId);
            throw new AppException(RunningErrorCode.RUN_ALREADY_ACTIVE);
        } catch (RuntimeException e) {
            deviceSessions.releaseNow(device.getDeviceId(), runId);
            throw e;
        }
        log.info("User {} started run {} on route {} ({} m)", userId, run.getId(), run.getRouteId(), run.getRouteDistanceM());
        return RunMapper.toSession(run, RunMetrics.live(run, liveStore.initial(run), now, properties), List.of());
    }

    @Override
    @Transactional(readOnly = true)
    public RunSessionResponse current(String userId) {
        Run run = runRepository.findActive(userId).orElseThrow(() -> new AppException(RunningErrorCode.NO_ACTIVE_RUN));
        return session(run, liveStore.load(run));
    }

    @Override
    @Transactional
    public RunSessionResponse pause(String userId) {
        return transition(userId, (run) -> {
            LocalDateTime now = TimeUtils.now(clock);
            LiveRunState live = liveStore.load(run);
            run.pause(now);
            logTransition(run, RunStatus.RUNNING, "PAUSE", now);
            // Điểm đầu tiên sau khi tiếp tục sẽ là mốc mới: không cộng quãng đường đi trong lúc tạm dừng
            live.setSegmentIndex(live.getSegmentIndex() + 1);
            // Ghi khi còn giữ khóa: bản tin GPS chờ khóa sẽ đọc segmentIndex mới (LockedRedisWrite)
            liveStore.saveInTransaction(live);
            return live;
        });
    }

    @Override
    @Transactional
    public RunSessionResponse resume(String userId) {
        return transition(userId, (run) -> {
            LocalDateTime now = TimeUtils.now(clock);
            LiveRunState live = liveStore.load(run);
            run.resume(now);
            logTransition(run, RunStatus.PAUSED, "RESUME", now);
            return live;
        });
    }

    @Override
    @Transactional
    public RunSummaryResponse finish(String userId) {
        Run run = lockActive(userId);
        return finishBySystem(run, FinishReason.MANUAL, TimeUtils.now(clock));
    }

    @Override
    @Transactional
    public RunSummaryResponse discard(String userId) {
        Run run = lockActive(userId);
        LocalDateTime now = TimeUtils.now(clock);
        RunStatus from = run.getStatus();
        run.discard(now);
        runRepository.save(run);
        logTransition(run, from, "DISCARD", now);
        safetyService.onRunEnded(run.getId(), now);
        String runId = run.getId();
        TransactionUtils.runAfterCommit(() -> {
            liveStore.clear(userId, runId);
            trackBuffer.clear(runId);
        });
        deviceSessions.releaseAfterCommit(run.getDeviceId(), runId);
        realtime.eventAfterCommit(userId, RunEventType.STATUS_CHANGED, runId, RunStatus.DISCARDED, null);
        log.info("User {} discarded run {}", userId, runId);
        return RunMapper.toSummary(run, now);
    }

    private RunSessionResponse transition(String userId, Function<Run, LiveRunState> action) {
        Run run = lockActive(userId);
        LiveRunState live = action.apply(run);
        runRepository.save(run);
        realtime.eventAfterCommit(userId, RunEventType.STATUS_CHANGED, run.getId(), run.getStatus(), null);
        return session(run, live);
    }

    private static boolean hasHeartCondition(BodyMetrics body) {
        return body.getConditionCodes() != null && body.getConditionCodes().contains(HEART_CONDITION_CODE);
    }

    /**
     * Người dùng tự đặt ngưỡng (hồ sơ sức khỏe) thì dùng đúng số đó. Không đặt: ngưỡng = tỉ lệ × nhịp tim tối đa
     * ước tính (220 − tuổi), có bệnh tim thì tỉ lệ thấp hơn; không có tuổi thì dùng ngưỡng mặc định.
     * Cắt về [100, 220] (ck của cột hr_alert_threshold). App hiển thị ngưỡng ước tính bằng đúng công thức này
     * (mobile utils/age.ts estimatedAlertThreshold) — đổi hằng số ở đây thì đổi cả ở app.
     */
    static short heartRateThreshold(BodyMetrics body, HeartRateProperties hr) {
        long threshold = body.getHrAlertThreshold() != null ? body.getHrAlertThreshold()
                : body.getAge() == null ? hr.getDefaultThreshold()
                : Math.round((hasHeartCondition(body) ? hr.getMaxRatioHeartCondition() : hr.getMaxRatio())
                * (220 - body.getAge()));
        return (short) Math.max(MIN_THRESHOLD, Math.min(MAX_THRESHOLD, threshold));
    }

    private static RouteType parseRouteType(String value) {
        try {
            return value == null ? null : RouteType.valueOf(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private Run lockActive(String userId) {
        return runRepository.lockActive(userId).orElseThrow(() -> new AppException(RunningErrorCode.NO_ACTIVE_RUN));
    }

    private RunSessionResponse session(Run run, LiveRunState live) {
        // Bộ đệm Redis đủ điểm thì vẽ từ đó; thiếu (Redis mất) thì từ điểm mốc trong database
        List<TrackSample> buffered = trackBuffer.read(run.getId());
        List<LatLng> track = buffered != null && buffered.size() == run.getPointsReceived()
                ? buffered.stream().filter(p -> p.accepted() && p.hasCoordinates())
                        .map(p -> new LatLng(p.latitude(), p.longitude())).toList()
                : pointRepository.findAcceptedWithCoordinates(run.getId()).stream()
                        .map(p -> new LatLng(p.getLatitude(), p.getLongitude())).toList();
        var update = RunMetrics.applyHeartRate(RunMetrics.live(run, live, TimeUtils.now(clock), properties),
                safetyService.currentState(run.getId()), properties);
        return RunMapper.toSession(run, update, GeoJsonUtils.sample(track, properties.getMaxSessionTrackPoints()));
    }

    // ---------- Vòng đời: kết thúc (tay hoặc hệ thống), nhật ký trạng thái, xóa dữ liệu ----------

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public RunSummaryResponse finishBySystem(Run run, FinishReason reason, LocalDateTime now) {
        RunStatus from = run.getStatus();
        run.finish(reason, now);
        Duration active = run.activeDuration(now);
        run.setCompletionRatio(BigDecimal.valueOf(Math.min(1.0, run.getDistanceM() / run.getRouteDistanceM()))
                .setScale(4, RoundingMode.HALF_UP));
        run.setCounted(run.getDistanceM() >= properties.getMinCountedDistanceM()
                && active.compareTo(properties.getMinCountedDuration()) >= 0);
        List<RunTrackPoint> points = finalTrack(run);
        runRepository.saveAndFlush(run);
        runRepository.writeTrackGeometry(run.getId(),
                TrackGeometry.toWkt(TrackGeometry.build(points, properties.getTrack().getSimplifyToleranceM())));
        List<SplitResponse> splits = SplitCalculator.compute(points);
        splitRepository.saveAll(splits.stream().map(s -> RunSplit.builder()
                .runId(run.getId())
                .kmIndex((short) s.getKmIndex())
                .durationSeconds(s.getDurationSeconds())
                .averageHeartRate(s.getAverageHeartRate() == null ? null : s.getAverageHeartRate().shortValue())
                .build()).toList());
        logTransition(run, from, reason.name(), now);
        safetyService.onRunEnded(run.getId(), now);
        // Chống gian lận: chỉ gắn cờ (FREQUENT_JUMPS, UNREALISTIC_PACE, quãng đường nghi ngờ), không đổi counted
        integrityService.onFinish(run, points, active);
        runRepository.save(run);
        saveHeartRateSeries(run, points);

        // Xóa tài khoản: không cộng thành tích cho tài khoản sắp bị xóa
        if (Boolean.TRUE.equals(run.getCounted()) && reason != FinishReason.ACCOUNT_DELETED) {
            eventPublisher.publishAfterCommit(KafkaTopics.RUN_COMPLETED, run.getUserId(),
                    RunCompletedPayload.builder()
                            .runId(run.getId())
                            .userId(run.getUserId())
                            .distanceMeters(Math.round(run.getDistanceM()))
                            .durationSeconds(active.toSeconds())
                            .startedAt(run.getStartedAt())
                            .endedAt(run.getFinishedAt())
                            .integrityStatus(run.getIntegrityStatus())
                            .suspectedRatio(run.getSuspectedRatio())
                            .integrityReasons(run.integrityReasonList())
                            .build());
        }
        if (reason != FinishReason.ACCOUNT_DELETED) {
            integrityService.publishFlagged(run);
        }
        RunSummaryResponse summary = RunMapper.toSummary(run, now);
        String userId = run.getUserId();
        String runId = run.getId();
        TransactionUtils.runAfterCommit(() -> {
            liveStore.clear(userId, runId);
            trackBuffer.clear(runId);
        });
        // Mọi cách kết thúc (tay, tự tới đích, AUTO_ABANDONED, ACCOUNT_DELETED): trả thiết bị cho tài khoản khác dùng
        deviceSessions.releaseAfterCommit(run.getDeviceId(), runId);
        if (reason != FinishReason.ACCOUNT_DELETED) {
            realtime.eventAfterCommit(userId, RunEventType.RUN_FINISHED, runId, RunStatus.FINISHED, summary);
        }
        log.info("Run {} of user {} finished ({}): {} m, counted={}", runId, userId, reason,
                Math.round(run.getDistanceM()), run.getCounted());
        return summary;
    }

    /**
     * Điểm dùng để tính lúc kết thúc. Bộ đệm Redis đủ (số phần tử = points_received, tính cả điểm đang chờ commit) →
     * FULL: kết quả như khi mọi điểm còn trong database; điểm cuối chưa lưu thì lưu thêm làm điểm mốc. Thiếu (Redis mất /
     * khởi động lại, buổi chạy dở lúc triển khai bản này) → KEYFRAMES: điểm trong database (điểm mốc; buổi cũ thì đủ).
     */
    private List<RunTrackPoint> finalTrack(Run run) {
        List<TrackSample> buffered = trackBuffer.read(run.getId());
        if (buffered != null && buffered.size() == run.getPointsReceived()) {
            run.setTrackSource(TrackSource.FULL);
            if (!buffered.isEmpty() && !buffered.get(buffered.size() - 1).keyframe()) {
                pointRepository.save(buffered.get(buffered.size() - 1).toPoint(run.getId()));
            }
            return buffered.stream().map(p -> p.toPoint(run.getId())).toList();
        }
        log.warn("Track buffer of run {} has {} of {} points: using keyframes from database", run.getId(),
                buffered == null ? "?" : buffered.size(), run.getPointsReceived());
        run.setTrackSource(TrackSource.KEYFRAMES);
        return pointRepository.findByRunIdOrderByRecordedAtAscIdAsc(run.getId());
    }

    // Chuỗi nhịp tim rút gọn cho biểu đồ (điểm chi tiết bị xóa sau retention); không có mẫu thì không lưu
    private void saveHeartRateSeries(Run run, List<RunTrackPoint> points) {
        Duration interval = properties.getTrack().getHeartRateSeriesInterval();
        List<long[]> samples = HeartRateSeriesBuilder.build(run.getStartedAt(), points, interval);
        if (!samples.isEmpty()) {
            seriesRepository.save(RunHeartRateSeries.builder()
                    .runId(run.getId())
                    .sampleIntervalS((short) interval.toSeconds())
                    .samples(samples)
                    .source(run.getTrackSource())
                    .createdAt(TimeUtils.now(clock))
                    .build());
        }
    }

    // Luôn gọi trong transaction của lệnh / kết thúc buổi chạy (trước khi gộp: Propagation.MANDATORY trên
    // RunLifecycleService.logTransition)
    private void logTransition(Run run, RunStatus from, String reason, LocalDateTime now) {
        statusLogRepository.save(RunStatusLog.builder()
                .runId(run.getId())
                .fromStatus(from)
                .toStatus(run.getStatus())
                .reason(reason)
                .createdAt(now)
                .build());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void deleteUserData(String userId) {
        runRepository.lockActive(userId).ifPresent(run -> finishBySystem(run, FinishReason.ACCOUNT_DELETED, TimeUtils.now(clock)));
        int deleted = runRepository.deleteAllByUserId(userId);
        int sos = sosRepository.deleteAllByUserId(userId);
        log.info("Deleted {} runs and {} SOS requests of deleted user {}", deleted, sos, userId);
    }
}
