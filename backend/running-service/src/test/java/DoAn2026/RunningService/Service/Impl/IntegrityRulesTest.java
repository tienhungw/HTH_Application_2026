package DoAn2026.RunningService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.RunningService.Configuration.RunningServiceProperties.IntegrityProperties;
import DoAn2026.RunningService.Entity.RunTrackPoint;
import DoAn2026.RunningService.Enums.IntegrityReason;
import DoAn2026.RunningService.Enums.PointRejectReason;
import DoAn2026.RunningService.Service.Impl.IntegrityState.OpenFlag;
import DoAn2026.RunningService.Service.Impl.IntegrityState.Sample;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Luật gian lận với đường chạy giả lập (mỗi 2 giây một điểm được chấp nhận, tốc độ và nhịp tim cho trước).
 * Ngưỡng mặc định: SUSTAINED > 20 km/h liên tục 60 s; MISMATCH > 14 km/h và nhịp tim < min(100, 50% x (220 - tuổi)).
 */
class IntegrityRulesTest {

    private static final IntegrityProperties P = new IntegrityProperties();
    private static final Short AGE = 25;

    @Test
    void walking5kmh_isClean() {
        assertThat(simulate(new Track().add(300, 5, 95))).isEmpty();
    }

    @Test
    void running10kmh_heartRate150_isClean() {
        assertThat(simulate(new Track().add(600, 10, 150))).isEmpty();
    }

    @Test
    void fastInterval18kmhFor40s_isClean() {
        assertThat(simulate(new Track().add(120, 10, 150).add(40, 18, 175).add(120, 10, 155))).isEmpty();
    }

    @Test
    void bicycle22kmh_heartRate110_for3min_isSustainedHighSpeed() {
        Set<IntegrityReason> reasons = simulate(new Track().add(60, 10, 140).add(180, 22, 110));
        assertThat(reasons).containsExactly(IntegrityReason.SUSTAINED_HIGH_SPEED);
    }

    @Test
    void sustainedFlag_isOneMergedInterval_withSuspectedDistance() {
        IntegrityState state = new IntegrityState();
        Track track = new Track().add(60, 10, 140).add(180, 22, 110);
        OpenFlag flag = null;
        for (Sample s : track.samples) {
            IntegrityRules.onSample(state, s, AGE, P);
            OpenFlag open = state.getOpen().get(IntegrityReason.SUSTAINED_HIGH_SPEED.name());
            if (open != null) {
                if (flag != null) {
                    assertThat(open).isSameAs(flag);   // cùng một khoảng được kéo dài, không mở khoảng mới
                }
                flag = open;
            }
        }
        assertThat(flag).isNotNull();
        assertThat(flag.avgSpeedKmh()).isGreaterThan(20);
        // Phần lớn 180 giây đạp xe (~1,1 km) nằm trong khoảng nghi ngờ
        assertThat(flag.distanceM()).isBetween(700.0, 1150.0);
    }

    @Test
    void speed16kmh_heartRate85_isSpeedHeartRateMismatch() {
        Set<IntegrityReason> reasons = simulate(new Track().add(180, 16, 85));
        assertThat(reasons).containsExactly(IntegrityReason.SPEED_HEART_RATE_MISMATCH);
    }

    @Test
    void speed16kmh_withoutHeartRate_skipsMismatchRule() {
        assertThat(simulate(new Track().add(180, 16, null))).isEmpty();
    }

    @Test
    void heartRateLimit_usesLowerOfAbsoluteAndRatio() {
        assertThat(IntegrityRules.heartRateLimit((short) 25, P)).isEqualTo(97.5);   // 50% x 195
        assertThat(IntegrityRules.heartRateLimit((short) 10, P)).isEqualTo(100.0);
        assertThat(IntegrityRules.heartRateLimit(null, P)).isEqualTo(100.0);
    }

    @Test
    void pauseBreaksWindow_noFlagAcrossSegments() {
        // Hai đoạn 40 giây nhanh cách nhau một lần tạm dừng: không nối thành 80 giây liên tục
        Track track = new Track().add(40, 24, 150);
        track.segment++;
        track.add(40, 24, 150);
        assertThat(simulate(track)).isEmpty();
    }

    @Test
    void frequentJumps_flagsMotorbikeLikeRun() {
        List<RunTrackPoint> points = new ArrayList<>();
        LocalDateTime t0 = TimeUtils.parse("2026-11-16T01:00:00Z");
        for (int i = 0; i < 40; i++) {
            boolean jump = i % 2 == 1;   // 20/40 điểm có GPS bị loại do nhảy
            points.add(RunTrackPoint.builder()
                    .recordedAt(t0.plusSeconds(2L * i))
                    .latitude(21.0).longitude(105.8)
                    .accepted(!jump)
                    .rejectReason(jump ? PointRejectReason.JUMP : null)
                    .segmentSpeedKmh(jump ? 40.0 : 9.0)
                    .cumulativeM(jump ? 0 : 5.0 * i)
                    .build());
        }
        OpenFlag flag = IntegrityRules.frequentJumps(points, P);
        assertThat(flag).isNotNull();
        assertThat(flag.getMaxSpeedKmh()).isEqualTo(40.0);

        // Dưới 10 điểm nhảy thì không gắn cờ dù tỉ lệ cao
        assertThat(IntegrityRules.frequentJumps(points.subList(0, 16), P)).isNull();
    }

    @Test
    void unrealisticPace_under2m50PerKm() {
        assertThat(IntegrityRules.unrealisticPace(5000, Duration.ofSeconds(800), P)).isTrue();    // 2:40/km
        assertThat(IntegrityRules.unrealisticPace(5000, Duration.ofSeconds(900), P)).isFalse();   // 3:00/km
        assertThat(IntegrityRules.unrealisticPace(800, Duration.ofSeconds(100), P)).isFalse();    // < 1 km
    }

    // Trả các lý do từng có khoảng nghi ngờ trong cả đường chạy
    private static Set<IntegrityReason> simulate(Track track) {
        IntegrityState state = new IntegrityState();
        Set<IntegrityReason> seen = EnumSet.noneOf(IntegrityReason.class);
        for (Sample s : track.samples) {
            seen.addAll(IntegrityRules.onSample(state, s, AGE, P));
        }
        return seen;
    }

    // Chuỗi điểm cách nhau 2 giây theo tốc độ (km/h) và nhịp tim (null = không đo được)
    private static final class Track {
        private final List<Sample> samples = new ArrayList<>();
        private long at = TimeUtils.toEpochMilli(TimeUtils.parse("2026-11-16T01:00:00Z"));
        private double cumulative = 0;
        private int segment = 0;

        Track add(int seconds, double speedKmh, Integer heartRate) {
            for (int i = 0; i < seconds; i += 2) {
                if (!samples.isEmpty()) {
                    at += 2000;
                    cumulative += speedKmh / 3.6 * 2;
                }
                samples.add(new Sample(at, cumulative, heartRate, segment));
            }
            return this;
        }
    }
}
