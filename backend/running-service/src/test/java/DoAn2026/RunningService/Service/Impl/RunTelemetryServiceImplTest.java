package DoAn2026.RunningService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Event.Payload.DevicePayloads.TelemetryReceivedPayload;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Entity.RunTrackPoint;
import DoAn2026.RunningService.Enums.FinishReason;
import DoAn2026.RunningService.Enums.PointRejectReason;
import DoAn2026.RunningService.Enums.RouteType;
import DoAn2026.RunningService.Enums.RunStatus;
import DoAn2026.RunningService.Repository.RunRepository;
import DoAn2026.RunningService.Repository.RunTrackPointRepository;
import DoAn2026.RunningService.Service.LiveRunState;
import DoAn2026.RunningService.Service.LiveRunStore;
import DoAn2026.RunningService.Service.RunIntegrityService;
import DoAn2026.RunningService.Service.RunRealtimePublisher;
import DoAn2026.RunningService.Service.RunSafetyService;
import DoAn2026.RunningService.Service.RunSessionService;
import DoAn2026.RunningService.Service.TrackBuffer;
import DoAn2026.RunningService.FakeRedis;
import DoAn2026.RunningService.TestRuns;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static DoAn2026.RunningService.TestRuns.DEVICE;
import static DoAn2026.RunningService.TestRuns.LAT;
import static DoAn2026.RunningService.TestRuns.LNG;
import static DoAn2026.RunningService.TestRuns.T0;
import static DoAn2026.RunningService.TestRuns.USER;
import static DoAn2026.RunningService.TestRuns.north;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Không có transaction: TransactionUtils.runAfterCommit chạy ngay, nên trạng thái Redis (mock) được ghi tức thì.
 */
class RunTelemetryServiceImplTest {

    private final RunRepository runRepository = mock(RunRepository.class);
    private final RunTrackPointRepository pointRepository = mock(RunTrackPointRepository.class);
    private final LiveRunStore liveStore = mock(LiveRunStore.class);
    private final RunSessionService lifecycle = mock(RunSessionService.class);
    private final RunRealtimePublisher realtime = mock(RunRealtimePublisher.class);
    private final RunSafetyService safetyService = mock(RunSafetyService.class);
    private final RunningProperties properties = TestRuns.properties();
    // Điểm mốc lưu vào database; mọi điểm đã xử lý nằm trong bộ đệm Redis (processed())
    private final List<RunTrackPoint> persisted = new ArrayList<>();
    private final FakeRedis redis = new FakeRedis();
    private final TrackBuffer buffer = new TrackBuffer(redis.template(), properties);
    private RunTelemetryServiceImpl service;
    private final RunIntegrityService integrityService = org.mockito.Mockito.mock(RunIntegrityService.class);
    private Run run;
    private LiveRunState live;

    @BeforeEach
    void setUp() {
        service = new RunTelemetryServiceImpl(runRepository, pointRepository, liveStore, lifecycle, safetyService, realtime, properties,
                Clock.fixed(TimeUtils.toInstant(T0.plusSeconds(3600)), ZoneOffset.UTC), integrityService, buffer);
        // Tuyến thẳng 5 km, đích ở xa: không tự kết thúc trong các test quãng đường
        run = TestRuns.running(RouteType.ONE_WAY, 5000, north(5000), LNG);
        live = LiveRunState.builder().runId(run.getId()).segmentIndex(0).build();
        when(runRepository.lockActive(USER)).thenAnswer(inv -> run.getStatus().isActive() ? Optional.of(run) : Optional.empty());
        when(liveStore.load(run)).thenAnswer(inv -> live);
        when(pointRepository.save(any())).thenAnswer(inv -> {
            persisted.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
    }

    private void send(int second, Double lat, Double lng, Double heartRate) {
        send(DEVICE, second, lat, lng, heartRate);
    }

    private void send(String device, int second, Double lat, Double lng, Double heartRate) {
        service.process(TelemetryReceivedPayload.builder()
                .userId(USER).deviceId(device).latitude(lat).longitude(lng).heartRate(heartRate)
                .recordedAt(T0.plusSeconds(second)).receivedAt(T0.plusSeconds(second)).build());
    }

    // Mọi điểm đã xử lý (như trước đây là mọi điểm được lưu vào run_track_points)
    private List<RunTrackPoint> processed() {
        return buffer.read(run.getId()).stream().map(p -> p.toPoint(run.getId())).toList();
    }

    private RunTrackPoint last() {
        List<RunTrackPoint> all = processed();
        return all.get(all.size() - 1);
    }

    @Test
    void firstPoint_isAnchor_thenSegmentsAreCounted() {
        send(0, LAT, LNG, null);
        assertThat(last().isAccepted()).isTrue();
        assertThat(last().getSegmentDistanceM()).isZero();
        send(4, north(10), LNG, null);                  // 10 m / 4 s = 9 km/h
        assertThat(last().isAccepted()).isTrue();
        assertThat(run.getDistanceM()).isCloseTo(10, within(0.05));
        assertThat(last().getCumulativeM()).isCloseTo(10, within(0.05));
        assertThat(run.getLastLat()).isEqualTo(north(10));
    }

    @Test
    void jump_isRejected_andAnchorKept() {
        send(0, LAT, LNG, null);
        send(9, north(100), LNG, null);                 // 100 m / 9 s = 40 km/h
        assertThat(last().isAccepted()).isFalse();
        assertThat(last().getRejectReason()).isEqualTo(PointRejectReason.JUMP);
        assertThat(run.getDistanceM()).isZero();
        assertThat(live.getLastLat()).isEqualTo(LAT);
        send(12, north(10), LNG, null);                 // tính lại từ mốc cũ: 10 m / 12 s
        assertThat(last().isAccepted()).isTrue();
        assertThat(run.getDistanceM()).isCloseTo(10, within(0.05));
    }

    @Test
    void motorbike40kmh_keepsOldDistanceLogic_andIsFrequentJumps() {
        // 40 km/h trong 3 phút: mọi đoạn > 30 km/h bị loại JUMP như logic cũ (quãng đường không cộng),
        // sau 60 giây mất mốc thì điểm kế tiếp làm mốc mới (GAP_ANCHOR)
        for (int second = 0; second <= 180; second += 2) {
            send(second, north(40 / 3.6 * second), LNG, 95.0);
        }
        assertThat(run.getDistanceM()).isZero();
        long jumps = processed().stream().filter(p -> p.getRejectReason() == PointRejectReason.JUMP).count();
        assertThat(jumps).isGreaterThan(80);
        assertThat(IntegrityRules.frequentJumps(processed(), properties.getIntegrity())).isNotNull();
        // Điểm được chấp nhận (mốc) vẫn được đưa cho bộ phát hiện, điểm JUMP thì không
        verify(integrityService, org.mockito.Mockito.atLeastOnce()).onAcceptedPoint(any(), any());
    }

    @Test
    void movementUnderTwoMeters_isNoise() {
        send(0, LAT, LNG, null);
        send(2, north(1.5), LNG, null);
        assertThat(last().getRejectReason()).isEqualTo(PointRejectReason.NOISE);
        assertThat(run.getDistanceM()).isZero();
        send(4, north(3), LNG, null);                   // so với mốc cũ: 3 m, được cộng
        assertThat(run.getDistanceM()).isCloseTo(3, within(0.05));
    }

    @Test
    void afterResume_firstPointIsNewAnchor() {
        send(0, LAT, LNG, null);
        send(4, north(10), LNG, null);
        run.pause(T0.plusSeconds(5));
        live.setSegmentIndex(1);                         // tạm dừng tăng chỉ số đoạn
        send(30, north(200), LNG, null);                 // đi bộ trong lúc tạm dừng
        assertThat(last().getRejectReason()).isEqualTo(PointRejectReason.PAUSED);
        assertThat(run.getLastLat()).isEqualTo(north(200));
        run.resume(T0.plusSeconds(60));
        send(62, north(300), LNG, null);
        assertThat(last().isAccepted()).isTrue();
        assertThat(last().getSegmentIndex()).isEqualTo(1);
        assertThat(last().getSegmentDistanceM()).isZero();
        assertThat(run.getDistanceM()).isCloseTo(10, within(0.05));
    }

    @Test
    void gapOver60Seconds_startsNewAnchor() {
        send(0, LAT, LNG, null);
        send(90, north(200), LNG, null);
        assertThat(last().isAccepted()).isTrue();
        assertThat(last().getRejectReason()).isEqualTo(PointRejectReason.GAP_ANCHOR);
        assertThat(run.getDistanceM()).isZero();
        send(94, north(210), LNG, null);
        assertThat(run.getDistanceM()).isCloseTo(10, within(0.05));
    }

    @Test
    void otherDevice_isIgnored() {
        send(UUID.randomUUID().toString(), 0, LAT, LNG, 120.0);
        assertThat(processed()).isEmpty();
        assertThat(run.getHeartRateSamples()).isZero();
    }

    @Test
    void heartRateWithoutGps_isStillRecorded() {
        send(0, null, null, 132.4);
        assertThat(last().getRejectReason()).isEqualTo(PointRejectReason.NO_GPS);
        assertThat(last().getHeartRate()).isEqualTo((short) 132);
        assertThat(run.getMaxHeartRate()).isEqualTo((short) 132);
        assertThat(live.getCurrentHeartRate()).isEqualTo(132);
        verify(safetyService).onSample(run.getId(), (short) 132, T0);
        send(2, null, null, 300.0);                      // ngoài 30–250: bỏ
        assertThat(run.getHeartRateSamples()).isEqualTo(1);
    }

    @Test
    void calories_oneKmAtTenKmh_seventyKg() {
        // 100 đoạn 10 m, mỗi đoạn 3.6 giây = 10 km/h: tổng 1 km trong 360 giây
        for (int i = 0; i <= 100; i++) {
            service.process(TelemetryReceivedPayload.builder().userId(USER).deviceId(DEVICE)
                    .latitude(north(i * 10.0)).longitude(LNG)
                    .recordedAt(T0.plus(1000 + i * 3600L, java.time.temporal.ChronoUnit.MILLIS)).build());
        }
        assertThat(run.getDistanceM()).isCloseTo(1000, within(1.0));
        assertThat(run.getCalories()).isCloseTo(9.6633 * 70 * 0.1, within(0.1));
    }

    @Test
    void loopAtStartWithLowProgress_doesNotFinish() {
        run = TestRuns.loop(1000);
        when(liveStore.load(run)).thenAnswer(inv -> live);
        run.setDistanceM(296);
        live.setLastLat(north(4));
        live.setLastLng(LNG);
        live.setLastAcceptedAt(TimeUtils.toEpochMilli(T0));
        live.setLastAcceptedSegment(0);
        send(2, LAT, LNG, null);                         // về đúng điểm xuất phát, progress 0.3
        verify(lifecycle, never()).finishBySystem(any(), any(), any());
    }

    @Test
    void within8mAndProgress96_finishes() {
        Run oneWay = arrivalRun(955);
        send(4, oneWay.getRouteEndLat() - 8 * TestRuns.DEG_PER_M, LNG, null);   // +17 m: progress 0.972
        verify(lifecycle).finishBySystem(same(oneWay), eq(FinishReason.AUTO_ARRIVED), any(LocalDateTime.class));
    }

    @Test
    void within20mAndProgress102_finishes() {
        Run oneWay = arrivalRun(1015);
        send(2, oneWay.getRouteEndLat() - 20 * TestRuns.DEG_PER_M, LNG, null);
        verify(lifecycle).finishBySystem(same(oneWay), eq(FinishReason.AUTO_ARRIVED), any(LocalDateTime.class));
    }

    @Test
    void within20mButProgress96_doesNotFinish() {
        Run oneWay = arrivalRun(955);
        send(2, oneWay.getRouteEndLat() - 20 * TestRuns.DEG_PER_M, LNG, null);
        verify(lifecycle, never()).finishBySystem(any(), any(), any());
    }

    // Tuyến 1 km, đã chạy distanceBefore m, mốc cách điểm mới vài mét (đoạn cuối cộng thêm ~5 m)
    private Run arrivalRun(double distanceBefore) {
        run = TestRuns.running(RouteType.ONE_WAY, 1000, north(1000), LNG);
        when(liveStore.load(run)).thenAnswer(inv -> live);
        run.setDistanceM(distanceBefore);
        live.setLastLat(north(1000) - 25 * TestRuns.DEG_PER_M);
        live.setLastLng(LNG);
        live.setLastAcceptedAt(TimeUtils.toEpochMilli(T0));
        live.setLastAcceptedSegment(0);
        assertThat(run.getStatus()).isEqualTo(RunStatus.RUNNING);
        return run;
    }
}
