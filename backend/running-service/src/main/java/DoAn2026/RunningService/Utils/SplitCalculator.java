package DoAn2026.RunningService.Utils;

import DoAn2026.RunningService.Entity.RunTrackPoint;
import DoAn2026.RunningService.Enums.PointRejectReason;
import DoAn2026.RunningService.Dto.Response.SplitResponse;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Thời gian từng km từ các điểm GPS (lúc kết thúc buổi chạy).
 * Thời điểm chạm mốc mỗi km nội suy tuyến tính giữa hai điểm được chấp nhận liên tiếp. Đồng hồ chỉ chạy
 * trong cùng một đoạn: khoảng tạm dừng và khoảng mất tín hiệu (điểm mốc mới) không tính vào km nào.
 */
public final class SplitCalculator {
    private SplitCalculator() {}

    private static final double KM = 1000.0;

    /**
     * @param points mọi điểm của buổi chạy theo thời gian (điểm không được chấp nhận chỉ dùng cho nhịp tim)
     */
    public static List<SplitResponse> compute(List<RunTrackPoint> points) {
        List<RunTrackPoint> accepted = points.stream().filter(RunTrackPoint::isAccepted).toList();
        List<SplitResponse> splits = new ArrayList<>();
        if (accepted.size() < 2) {
            return splits;
        }
        double[] activeSeconds = new double[accepted.size()];
        for (int i = 1; i < accepted.size(); i++) {
            RunTrackPoint prev = accepted.get(i - 1);
            RunTrackPoint cur = accepted.get(i);
            boolean connected = cur.getSegmentIndex() == prev.getSegmentIndex()
                    && cur.getRejectReason() != PointRejectReason.GAP_ANCHOR;
            double dt = Duration.between(prev.getRecordedAt(), cur.getRecordedAt()).toMillis() / 1000.0;
            activeSeconds[i] = activeSeconds[i - 1] + (connected ? Math.max(0, dt) : 0);
        }
        int km = 1;
        double markTime = 0;
        for (int i = 1; i < accepted.size(); i++) {
            double fromM = accepted.get(i - 1).getCumulativeM();
            double toM = accepted.get(i).getCumulativeM();
            while (toM >= km * KM) {
                double fraction = toM > fromM ? (km * KM - fromM) / (toM - fromM) : 1.0;
                double reached = activeSeconds[i - 1] + fraction * (activeSeconds[i] - activeSeconds[i - 1]);
                int duration = (int) Math.max(1, Math.round(reached - markTime));
                splits.add(SplitResponse.builder()
                        .kmIndex(km)
                        .durationSeconds(duration)
                        .averageHeartRate(averageHeartRate(points, (km - 1) * KM, km * KM))
                        .build());
                markTime = reached;
                km++;
            }
        }
        return splits;
    }

    // Nhịp tim trung bình của mọi bản tin có nhịp tim khi quãng đường cộng dồn nằm trong km đó
    private static Integer averageHeartRate(List<RunTrackPoint> points, double fromM, double toM) {
        long sum = 0;
        int count = 0;
        for (RunTrackPoint p : points) {
            if (p.getHeartRate() != null && p.getCumulativeM() > fromM && p.getCumulativeM() <= toM) {
                sum += p.getHeartRate();
                count++;
            }
        }
        return count == 0 ? null : (int) Math.round((double) sum / count);
    }
}
