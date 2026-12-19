package DoAn2026.RunningService.Utils;

import DoAn2026.RunningService.Entity.RunTrackPoint;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Chuỗi nhịp tim rút gọn lưu lúc kết thúc (run_heart_rate_series): các mẫu có nhịp tim chia theo khoảng interval tính từ
 * lúc bắt đầu, mỗi khoảng một mẫu [giây trung bình, bpm trung bình] (làm tròn). Trung bình / tối đa của cả buổi vẫn lấy
 * từ runs (tính trên mọi mẫu lúc đang chạy), không từ chuỗi này.
 */
public final class HeartRateSeriesBuilder {
    private HeartRateSeriesBuilder() {}

    public static List<long[]> build(LocalDateTime startedAt, List<RunTrackPoint> points, Duration interval) {
        long step = Math.max(1, interval.toSeconds());
        List<long[]> samples = new ArrayList<>();
        long bucket = -1;
        long sumT = 0;
        long sumBpm = 0;
        int count = 0;
        for (RunTrackPoint p : points) {
            if (p.getHeartRate() == null) {
                continue;
            }
            long t = Math.max(0, Duration.between(startedAt, p.getRecordedAt()).toSeconds());
            if (t / step != bucket && count > 0) {
                samples.add(new long[]{Math.round((double) sumT / count), Math.round((double) sumBpm / count)});
                sumT = 0;
                sumBpm = 0;
                count = 0;
            }
            bucket = t / step;
            sumT += t;
            sumBpm += p.getHeartRate();
            count++;
        }
        if (count > 0) {
            samples.add(new long[]{Math.round((double) sumT / count), Math.round((double) sumBpm / count)});
        }
        return samples;
    }
}
