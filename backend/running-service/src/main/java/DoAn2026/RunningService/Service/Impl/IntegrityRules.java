package DoAn2026.RunningService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.RunningService.Configuration.RunningServiceProperties.IntegrityProperties;
import DoAn2026.RunningService.Entity.RunTrackPoint;
import DoAn2026.RunningService.Enums.IntegrityReason;
import DoAn2026.RunningService.Enums.PointRejectReason;
import DoAn2026.RunningService.Service.Impl.IntegrityState.OpenFlag;
import DoAn2026.RunningService.Service.Impl.IntegrityState.Sample;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Luật phát hiện gian lận của buổi chạy (thuần, không I/O; RunIntegrityMonitor lưu kết quả).
 * Không đụng tới cách tính quãng đường: chỉ đọc các điểm đã được chấp nhận theo logic cũ.
 * Các tín hiệu là "nghi ngờ", không phải kết luận.
 */
final class IntegrityRules {
    private IntegrityRules() {}

    /**
     * Thêm một điểm được chấp nhận vào cửa sổ và đánh giá SUSTAINED_HIGH_SPEED, SPEED_HEART_RATE_MISMATCH.
     * Khoảng đang mở nằm trong state.open (mới mở thì flagId = null); khoảng hết điều kiện thì bị xóa khỏi state.open.
     *
     * @param age tuổi người chạy (null nếu không biết) để tính ngưỡng nhịp tim
     * @return lý do có khoảng nghi ngờ đang mở sau điểm này
     */
    public static List<IntegrityReason> onSample(IntegrityState state, Sample sample, Short age, IntegrityProperties p) {
        List<Sample> samples = state.getSamples();
        // Đoạn mới (vừa tiếp tục sau tạm dừng, mất tín hiệu lâu): không nối cửa sổ qua khoảng nghỉ
        if (!samples.isEmpty() && samples.get(samples.size() - 1).getSegment() != sample.getSegment()) {
            samples.clear();
            state.setHighSpeedSince(null);
            state.setHighSpeedSinceCumM(null);
            state.getOpen().remove(IntegrityReason.SUSTAINED_HIGH_SPEED.name());
            state.getOpen().remove(IntegrityReason.SPEED_HEART_RATE_MISMATCH.name());
        }
        samples.add(sample);
        long windowStart = sample.getAt() - p.getWindow().toMillis();
        samples.removeIf(s -> s.getAt() < windowStart);

        Sample first = samples.get(0);
        long spanMs = sample.getAt() - first.getAt();
        List<IntegrityReason> active = new ArrayList<>();
        if (spanMs < p.getMinWindowSpan().toMillis()) {
            // Cửa sổ quá ngắn: chưa đủ dữ liệu, giữ nguyên các khoảng đang mở
            state.getOpen().keySet().forEach(k -> active.add(IntegrityReason.valueOf(k)));
            return active;
        }
        double windowSpeedKmh = (sample.getCumulativeM() - first.getCumulativeM()) / (spanMs / 1000.0) * 3.6;

        // SUSTAINED_HIGH_SPEED: tốc độ trung bình trượt > ngưỡng liên tục >= sustainedMinDuration
        String sustained = IntegrityReason.SUSTAINED_HIGH_SPEED.name();
        if (windowSpeedKmh > p.getSustainedSpeedKmh()) {
            if (state.getHighSpeedSince() == null) {
                state.setHighSpeedSince(first.getAt());
                state.setHighSpeedSinceCumM(first.getCumulativeM());
            }
            if (sample.getAt() - state.getHighSpeedSince() >= p.getSustainedMinDuration().toMillis()) {
                OpenFlag flag = state.getOpen().computeIfAbsent(sustained, k ->
                        new OpenFlag(null, state.getHighSpeedSince(), state.getHighSpeedSinceCumM(), 0, 0, 0, null));
                extend(flag, sample, windowSpeedKmh, null);
                active.add(IntegrityReason.SUSTAINED_HIGH_SPEED);
            }
        } else {
            state.setHighSpeedSince(null);
            state.setHighSpeedSinceCumM(null);
            state.getOpen().remove(sustained);
        }

        // SPEED_HEART_RATE_MISMATCH: không có đủ nhịp tim thì bỏ qua luật này
        String mismatch = IntegrityReason.SPEED_HEART_RATE_MISMATCH.name();
        List<Integer> heartRates = samples.stream().map(Sample::getHeartRate).filter(h -> h != null).toList();
        double avgHeartRate = heartRates.stream().mapToInt(Integer::intValue).average().orElse(0);
        if (heartRates.size() >= p.getMismatchMinHeartRateSamples()
                && windowSpeedKmh > p.getMismatchSpeedKmh()
                && avgHeartRate < heartRateLimit(age, p)) {
            OpenFlag flag = state.getOpen().computeIfAbsent(mismatch, k ->
                    new OpenFlag(null, first.getAt(), first.getCumulativeM(), 0, 0, 0, null));
            extend(flag, sample, windowSpeedKmh, avgHeartRate);
            active.add(IntegrityReason.SPEED_HEART_RATE_MISMATCH);
        } else {
            state.getOpen().remove(mismatch);
        }
        return active;
    }

    // Ngưỡng thấp hơn trong hai: mismatchMaxHeartRate và tỉ lệ x nhịp tim tối đa ước tính (220 - tuổi)
    public static double heartRateLimit(Short age, IntegrityProperties p) {
        double limit = p.getMismatchMaxHeartRate();
        if (age != null && age > 0) {
            limit = Math.min(limit, p.getMismatchMaxHeartRateRatio() * (220 - age));
        }
        return limit;
    }

    private static void extend(OpenFlag flag, Sample sample, double windowSpeedKmh, Double avgHeartRate) {
        flag.setEndAt(sample.getAt());
        flag.setEndCumM(sample.getCumulativeM());
        flag.setMaxSpeedKmh(Math.max(flag.getMaxSpeedKmh(), windowSpeedKmh));
        if (avgHeartRate != null) {
            flag.setAvgHeartRate(avgHeartRate);
        }
    }

    /**
     * FREQUENT_JUMPS lúc kết thúc: số điểm bị loại do JUMP > frequentJumpsRatio số điểm có GPS và >= frequentJumpsMinPoints.
     *
     * @return khoảng từ điểm nhảy đầu tới cuối (quãng đường đã tính trong khoảng đó), null nếu không gắn cờ
     */
    public static OpenFlag frequentJumps(List<RunTrackPoint> points, IntegrityProperties p) {
        long withGps = points.stream().filter(pt -> pt.getLatitude() != null && pt.getLongitude() != null).count();
        long jumpCount = points.stream().filter(pt -> pt.getRejectReason() == PointRejectReason.JUMP).count();
        return frequentJumps(points, withGps, jumpCount, p);
    }

    /**
     * Như trên nhưng số điểm có GPS và số điểm JUMP lấy từ bộ đếm của buổi chạy (runs.points_with_gps, points_jump):
     * dùng được khi points chỉ là điểm mốc. Khoảng gắn cờ (điểm JUMP đầu – cuối) vẫn lấy từ danh sách.
     */
    public static OpenFlag frequentJumps(List<RunTrackPoint> points, long withGps, long jumpCount, IntegrityProperties p) {
        List<RunTrackPoint> jumps = points.stream().filter(pt -> pt.getRejectReason() == PointRejectReason.JUMP).toList();
        if (withGps == 0 || jumpCount < p.getFrequentJumpsMinPoints() || jumpCount <= p.getFrequentJumpsRatio() * withGps
                || jumps.isEmpty()) {
            return null;
        }
        LocalDateTime from = jumps.get(0).getRecordedAt();
        LocalDateTime to = jumps.get(jumps.size() - 1).getRecordedAt();
        double startCum = cumulativeAt(points, from);
        double endCum = cumulativeAt(points, to);
        double maxSpeed = jumps.stream().map(RunTrackPoint::getSegmentSpeedKmh).filter(v -> v != null)
                .mapToDouble(Double::doubleValue).max().orElse(0);
        return new OpenFlag(null, TimeUtils.toEpochMilli(from), startCum, TimeUtils.toEpochMilli(to), endCum, maxSpeed, null);
    }

    /**
     * UNREALISTIC_PACE lúc kết thúc: nhịp độ trung bình cả buổi nhanh hơn ngưỡng với quãng đường đủ dài.
     */
    public static boolean unrealisticPace(double distanceM, Duration active, IntegrityProperties p) {
        if (distanceM < p.getUnrealisticPaceMinDistanceM() || active.isZero() || active.isNegative()) {
            return false;
        }
        double secondsPerKm = active.toMillis() / 1000.0 / (distanceM / 1000.0);
        return secondsPerKm < p.getUnrealisticPaceSecondsPerKm();
    }

    // Quãng đường cộng dồn của điểm được chấp nhận cuối cùng tại hoặc trước thời điểm at
    static double cumulativeAt(List<RunTrackPoint> points, LocalDateTime at) {
        double cumulative = 0;
        for (RunTrackPoint point : points) {
            if (point.getRecordedAt().isAfter(at)) {
                break;
            }
            if (point.isAccepted()) {
                cumulative = point.getCumulativeM();
            }
        }
        return cumulative;
    }
}
