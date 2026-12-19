package DoAn2026.RunningService.Service;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.RunningService.Entity.RunTrackPoint;
import DoAn2026.RunningService.Enums.PointRejectReason;

import java.time.LocalDateTime;

/**
 * Một điểm trong bộ đệm Redis running:points:{runId}: đủ trường để tính đường đã chạy, thời gian từng km, luật chống
 * gian lận lúc kết thúc và biểu đồ nhịp tim như khi đọc từ run_track_points.
 *
 * <p>Dạng lưu: {@code recordedAtMs|lat|lng|bpm|accepted|rejectReason|segment|cumulativeM|segmentDistanceM|segmentSpeedKmh|keyframe}, trường
 * null để trống (khoảng 80–110 byte). Số thực ghi bằng Double.toString nên đọc lại đúng từng bit (kết quả tính giống hệt
 * khi đọc từ database). keyframe = 1 nếu điểm cũng được lưu vào run_track_points.
 */
public record TrackSample(long recordedAt, Double latitude, Double longitude, Short heartRate, boolean accepted,
                          PointRejectReason rejectReason, int segmentIndex, double cumulativeM, double segmentDistanceM,
                          Double segmentSpeedKmh,
                          boolean keyframe) {

    private static final String SEP = "|";

    public static TrackSample of(RunTrackPoint p, boolean keyframe) {
        return new TrackSample(TimeUtils.toEpochMilli(p.getRecordedAt()), p.getLatitude(), p.getLongitude(), p.getHeartRate(),
                p.isAccepted(), p.getRejectReason(), p.getSegmentIndex(), p.getCumulativeM(), p.getSegmentDistanceM(),
                p.getSegmentSpeedKmh(), keyframe);
    }

    public boolean hasCoordinates() {
        return latitude != null && longitude != null;
    }

    public String encode() {
        return recordedAt + SEP + str(latitude) + SEP + str(longitude) + SEP + str(heartRate) + SEP + (accepted ? 1 : 0)
                + SEP + (rejectReason == null ? "" : rejectReason.name()) + SEP + segmentIndex + SEP + cumulativeM
                + SEP + segmentDistanceM + SEP + str(segmentSpeedKmh) + SEP + (keyframe ? 1 : 0);
    }

    public static TrackSample decode(String value) {
        String[] f = value.split("\\|", -1);
        if (f.length != 11) {
            throw new IllegalArgumentException("Bad track sample: " + value);
        }
        return new TrackSample(Long.parseLong(f[0]), dbl(f[1]), dbl(f[2]),
                f[3].isEmpty() ? null : Short.valueOf(f[3]), "1".equals(f[4]),
                f[5].isEmpty() ? null : PointRejectReason.valueOf(f[5]), Integer.parseInt(f[6]),
                Double.parseDouble(f[7]), Double.parseDouble(f[8]), dbl(f[9]), "1".equals(f[10]));
    }

    /**
     * Đối tượng điểm (chưa lưu, id null) để dùng chung thuật toán với điểm đọc từ database.
     */
    public RunTrackPoint toPoint(String runId) {
        return RunTrackPoint.builder()
                .runId(runId)
                .segmentIndex(segmentIndex)
                .recordedAt(TimeUtils.fromEpochMilli(recordedAt))
                .receivedAt(TimeUtils.fromEpochMilli(recordedAt))
                .latitude(latitude)
                .longitude(longitude)
                .heartRate(heartRate)
                .accepted(accepted)
                .rejectReason(rejectReason)
                .cumulativeM(cumulativeM)
                .segmentDistanceM(segmentDistanceM)
                .segmentSpeedKmh(segmentSpeedKmh)
                .build();
    }

    private static String str(Object v) {
        return v == null ? "" : v.toString();
    }

    private static Double dbl(String v) {
        return v.isEmpty() ? null : Double.valueOf(v);
    }
}
