package DoAn2026.RunningService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Enums.DeviceConnectionStatus;
import DoAn2026.Common.Event.Payload.DevicePayloads.DeviceStatusChangedPayload;
import DoAn2026.Common.Event.Payload.DevicePayloads.TelemetryReceivedPayload;
import DoAn2026.Common.Utils.GeoUtils;
import DoAn2026.Common.Utils.RunningMet;
import DoAn2026.Common.Utils.TransactionUtils;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.KeyframeProperties;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import DoAn2026.RunningService.Dto.Realtime.LiveRunUpdate;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Entity.RunTrackPoint;
import DoAn2026.RunningService.Enums.AlertPhase;
import DoAn2026.RunningService.Enums.FinishReason;
import DoAn2026.RunningService.Enums.PointRejectReason;
import DoAn2026.RunningService.Enums.RunEventType;
import DoAn2026.RunningService.Enums.RunStatus;
import DoAn2026.RunningService.Repository.RunRepository;
import DoAn2026.RunningService.Repository.RunTrackPointRepository;
import DoAn2026.RunningService.Service.HeartRateState;
import DoAn2026.RunningService.Service.LiveRunState.WindowPoint;
import DoAn2026.RunningService.Service.LiveRunState;
import DoAn2026.RunningService.Service.LiveRunStore;
import DoAn2026.RunningService.Service.RunIntegrityService;
import DoAn2026.RunningService.Service.RunRealtimePublisher;
import DoAn2026.RunningService.Service.RunSafetyService;
import DoAn2026.RunningService.Service.RunSessionService;
import DoAn2026.RunningService.Service.RunTelemetryService;
import DoAn2026.RunningService.Service.TrackBuffer;
import DoAn2026.RunningService.Service.TrackSample;
import DoAn2026.RunningService.Utils.RunMetrics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Mỗi bản tin xử lý trong transaction của IdempotentEventHandler, khóa dòng buổi chạy (cùng khóa với các API
 * tạm dừng/kết thúc). Kafka đã sắp đúng thứ tự theo userId nên các điểm của một người đến lần lượt.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RunTelemetryServiceImpl implements RunTelemetryService {

    private static final int MIN_HEART_RATE = 30;
    private static final int MAX_HEART_RATE = 250;

    private final RunRepository runRepository;
    private final RunTrackPointRepository pointRepository;
    private final LiveRunStore liveStore;
    private final RunSessionService sessionService;
    private final RunSafetyService safetyService;
    private final RunRealtimePublisher realtime;
    private final RunningProperties properties;
    private final Clock clock;
    private final RunIntegrityService integrityService;
    private final TrackBuffer trackBuffer;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void process(TelemetryReceivedPayload payload) {
        if (payload.getUserId() == null) {
            return;
        }
        Run run = runRepository.lockActive(payload.getUserId()).orElse(null);
        // Không chạy, hoặc bản tin từ thiết bị khác (người dùng vừa đổi thiết bị): bỏ qua
        if (run == null || payload.getDeviceId() == null || !payload.getDeviceId().equals(run.getDeviceId())) {
            return;
        }
        LocalDateTime now = TimeUtils.now(clock);
        LocalDateTime receivedAt = payload.getReceivedAt() != null ? payload.getReceivedAt() : now;
        LocalDateTime recordedAt = payload.getRecordedAt() != null ? payload.getRecordedAt() : receivedAt;
        LiveRunState live = liveStore.load(run);

        Short heartRate = validHeartRate(payload.getHeartRate());
        if (heartRate != null) {
            // Ghi nhịp tim cả khi không có GPS hoặc đang tạm dừng (7C dùng để cảnh báo)
            run.recordHeartRate(heartRate);
            live.setCurrentHeartRate((int) heartRate);
        }
        RunTrackPoint point = RunTrackPoint.builder()
                .runId(run.getId())
                .segmentIndex(live.getSegmentIndex())
                .recordedAt(recordedAt)
                .receivedAt(receivedAt)
                .heartRate(heartRate)
                .build();

        boolean hasGps = payload.getLatitude() != null && payload.getLongitude() != null
                && Math.abs(payload.getLatitude()) <= 90 && Math.abs(payload.getLongitude()) <= 180;
        if (!hasGps) {
            reject(point, PointRejectReason.NO_GPS, run);
            // Thiết bị vẫn gửi dữ liệu: không coi là bỏ dở (job abandon-no-data)
            run.setLastPointAt(recordedAt);
            record(run, live, point, false, false);
            complete(run, live, now, heartRate, recordedAt);
            return;
        }
        point.setLatitude(payload.getLatitude());
        point.setLongitude(payload.getLongitude());

        if (run.getStatus() == RunStatus.PAUSED) {
            // Cập nhật vị trí hiển thị nhưng không cộng quãng đường đi trong lúc tạm dừng
            reject(point, PointRejectReason.PAUSED, run);
            updatePosition(run, point);
            record(run, live, point, false, false);
            complete(run, live, now, heartRate, recordedAt);
            return;
        }

        boolean gap = live.hasAnchorInCurrentSegment()
                && Duration.ofMillis(TimeUtils.toEpochMilli(recordedAt) - live.getLastAcceptedAt())
                .compareTo(properties.getMaxGapForDistance()) > 0;
        boolean anchor = !live.hasAnchorInCurrentSegment() || gap;
        if (anchor) {
            // Điểm đầu của đoạn (mới bắt đầu, vừa tiếp tục, hoặc mất tín hiệu quá lâu): làm mốc, không nối đoạn
            point.setAccepted(true);
            point.setRejectReason(gap ? PointRejectReason.GAP_ANCHOR : null);
            point.setCumulativeM(run.getDistanceM());
            moveAnchor(live, point, run.getDistanceM(), true);
            updatePosition(run, point);
        } else {
            double seconds = (TimeUtils.toEpochMilli(recordedAt) - live.getLastAcceptedAt()) / 1000.0;
            if (seconds <= 0) {
                // Trùng hoặc đến muộn hơn điểm mốc: bỏ qua, không lưu
                log.debug("Ignoring out-of-order point of run {} at {}", run.getId(), recordedAt);
                complete(run, live, now, heartRate, recordedAt);
                return;
            }
            double meters = GeoUtils.haversineMeters(live.getLastLat(), live.getLastLng(),
                    point.getLatitude(), point.getLongitude());
            double speedKmh = meters / seconds * 3.6;
            point.setSegmentSpeedKmh(RunMetrics.round(speedKmh, 2));
            if (speedKmh > properties.getMaxSegmentSpeedKmh()) {
                // GPS nhảy: không cộng và giữ nguyên điểm mốc, điểm sau tính lại từ mốc cũ
                reject(point, PointRejectReason.JUMP, run);
            } else if (meters < properties.getMinSegmentDistanceM()) {
                // Nhiễu khi đứng yên: không cộng, giữ mốc để các bước nhỏ vẫn được cộng dồn khi đi tiếp
                reject(point, PointRejectReason.NOISE, run);
                updatePosition(run, point);
            } else {
                run.setDistanceM(run.getDistanceM() + meters);
                run.setCalories(run.getCalories() + RunningMet.kcal(speedKmh, run.getWeightKg().doubleValue(), seconds));
                run.setMaxSpeedKmh(Math.max(run.getMaxSpeedKmh(), speedKmh));
                point.setAccepted(true);
                point.setSegmentDistanceM(meters);
                point.setCumulativeM(run.getDistanceM());
                moveAnchor(live, point, run.getDistanceM(), false);
                updatePosition(run, point);
            }
        }
        boolean suspicious = false;
        if (point.isAccepted()) {
            // Chỉ gắn cờ nghi gian lận, không ảnh hưởng quãng đường; lỗi ở đây không được làm mất điểm
            try {
                suspicious = integrityService.onAcceptedPoint(run, point);
            } catch (Exception e) {
                log.warn("Integrity check failed for run {}: {}", run.getId(), e.getMessage());
            }
        }

        boolean arrived = point.getRejectReason() != PointRejectReason.JUMP
                && RunMetrics.arrived(RunMetrics.distanceToFinish(run), RunMetrics.rawProgress(run), properties);
        // Điểm trong khoảng nghi gian lận và điểm làm buổi chạy kết thúc luôn được lưu
        record(run, live, point, anchor, suspicious || arrived);
        if (arrived) {
            sessionService.finishBySystem(run, FinishReason.AUTO_ARRIVED, now);
            return;
        }
        complete(run, live, now, heartRate, recordedAt);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void onDeviceStatusChanged(DeviceStatusChangedPayload payload) {
        if (payload.getUserId() == null || payload.getStatus() == null) {
            return;
        }
        Run run = runRepository.findActive(payload.getUserId()).orElse(null);
        if (run == null || (payload.getDeviceId() != null && !payload.getDeviceId().equals(run.getDeviceId()))) {
            return;
        }
        // Không tự tạm dừng: người dùng vẫn đang chạy, đoạn mất tín hiệu xử lý bằng max-gap-for-distance
        boolean connected = payload.getStatus() == DeviceConnectionStatus.ONLINE;
        TransactionUtils.runAfterCommit(() -> liveStore.setDeviceConnected(run.getId(), connected));
        realtime.eventAfterCommit(run.getUserId(),
                connected ? RunEventType.DEVICE_RECONNECTED : RunEventType.DEVICE_DISCONNECTED,
                run.getId(), run.getStatus(), Map.of("deviceConnected", connected));
    }

    /**
     * Mỗi điểm (như mọi điểm trước đây được lưu vào run_track_points): tăng bộ đếm của runs, nối vào bộ đệm Redis đủ
     * điểm (sau commit), và chỉ lưu vào database nếu là điểm mốc (KeyframePolicy). Quãng đường, calo, cảnh báo đã tính
     * trên điểm này như trước, không phụ thuộc việc nó có được lưu hay không.
     */
    private void record(Run run, LiveRunState live, RunTrackPoint point, boolean anchor, boolean mustKeep) {
        run.countPoint(point.getLatitude() != null && point.getLongitude() != null,
                point.getRejectReason() == PointRejectReason.JUMP);
        KeyframeProperties keyframe = properties.getTrack().getKeyframe();
        boolean keep = KeyframePolicy.shouldPersist(live, point, anchor, mustKeep || heartRateAlertOpen(run),
                run.getHrAlertThreshold(), keyframe);
        if (keep) {
            pointRepository.save(point);
            KeyframePolicy.remember(live, point, anchor, keyframe);
        }
        trackBuffer.append(run.getId(), TrackSample.of(point, keep));
    }

    private boolean heartRateAlertOpen(Run run) {
        HeartRateState state = safetyService.currentState(run.getId());
        return state != null && state.getPhase() == AlertPhase.ALERTING;
    }

    private static void reject(RunTrackPoint point, PointRejectReason reason, Run run) {
        point.setAccepted(false);
        point.setRejectReason(reason);
        point.setCumulativeM(run.getDistanceM());
    }

    private static void updatePosition(Run run, RunTrackPoint point) {
        run.setLastPointAt(point.getRecordedAt());
        run.setLastLat(point.getLatitude());
        run.setLastLng(point.getLongitude());
    }

    private static void moveAnchor(LiveRunState live, RunTrackPoint point, double cumulativeM, boolean resetWindow) {
        live.setLastLat(point.getLatitude());
        live.setLastLng(point.getLongitude());
        live.setLastAcceptedAt(TimeUtils.toEpochMilli(point.getRecordedAt()));
        live.setLastAcceptedSegment(point.getSegmentIndex());
        List<WindowPoint> window = resetWindow ? new ArrayList<>() : new ArrayList<>(live.getWindow());
        window.add(new WindowPoint(TimeUtils.toEpochMilli(point.getRecordedAt()), cumulativeM));
        live.setWindow(window);
    }

    /**
     * Ghi trạng thái Redis ngay (còn giữ khóa dòng buổi chạy, xem LockedRedisWrite). Sau commit: mẫu nhịp tim chuyển cho
     * RunSafetyService (transaction riêng, kể cả lúc tạm dừng: người chạy có thể dừng lại vì mệt); rồi đẩy số liệu nếu
     * đã qua live-push-interval kể từ lần đẩy trước.
     */
    private void complete(Run run, LiveRunState live, LocalDateTime now, Short heartRate, LocalDateTime recordedAt) {
        LiveRunUpdate update = RunMetrics.live(run, live, now, properties);
        String runId = run.getId();
        liveStore.saveInTransaction(live);
        TransactionUtils.runAfterCommit(() -> {
            if (heartRate != null) {
                try {
                    safetyService.onSample(runId, heartRate, recordedAt);
                } catch (Exception e) {
                    log.error("Heart-rate monitoring failed for run {}", runId, e);
                }
            }
            if (liveStore.tryAcquirePush(runId)) {
                RunMetrics.applyHeartRate(update, safetyService.currentState(runId), properties);
                realtime.sendLive(run.getUserId(), update);
            }
        });
    }

    private static Short validHeartRate(Double value) {
        if (value == null || value.isNaN()) {
            return null;
        }
        long bpm = Math.round(value);
        return bpm < MIN_HEART_RATE || bpm > MAX_HEART_RATE ? null : (short) bpm;
    }
}
