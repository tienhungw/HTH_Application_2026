package DoAn2026.RunningService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Utils.GeoUtils;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.KeyframeProperties;
import DoAn2026.RunningService.Entity.RunTrackPoint;
import DoAn2026.RunningService.Enums.PointRejectReason;
import DoAn2026.RunningService.Service.LiveRunState;

import java.util.Objects;

/**
 * Điểm nào được lưu vào run_track_points (điểm mốc). Mọi điểm vẫn vào bộ đệm Redis và vẫn được tính quãng đường, nhịp
 * độ, cảnh báo như trước; chỉ việc ghi xuống database bị lọc. Lưu khi thỏa ít nhất một điều kiện:
 * <ol>
 *   <li>Điểm mốc của đoạn (bắt đầu, vừa tiếp tục, GAP_ANCHOR) hoặc chưa có điểm mốc nào.</li>
 *   <li>Đã qua min-interval kể từ điểm mốc trước.</li>
 *   <li>Đã đi thêm min-distance-m kể từ điểm mốc trước.</li>
 *   <li>Đổi hướng quá min-heading-change-deg: hướng từ điểm mốc trước tới điểm này so với hướng giữa hai điểm mốc gần
 *       nhất (chỉ so khi đã cách điểm mốc heading-min-distance-m, tránh nhiễu GPS vài mét).</li>
 *   <li>Nhịp tim đổi ≥ min-heart-rate-change so với điểm mốc trước, hoặc ≥ ngưỡng cảnh báo của buổi chạy.</li>
 *   <li>Luôn lưu: điểm bị loại (JUMP, NOISE, NO_GPS), điểm tạm dừng có tọa độ đầu tiên của mỗi lần dừng, điểm trong
 *       khoảng đang bị nghi gian lận, điểm khi đang có cảnh báo nhịp tim, điểm làm buổi chạy kết thúc.</li>
 * </ol>
 * Thông tin điểm mốc trước nằm trong LiveRunState (Redis, ghi trong khóa); mất Redis thì LiveRunStore.rebuild lấy từ điểm
 * mốc cuối trong database.
 */
final class KeyframePolicy {

    private KeyframePolicy() {}

    /**
     * @param anchor    điểm là mốc đầu đoạn (không nối với điểm trước)
     * @param mustKeep  điểm trong khoảng nghi gian lận, đang có cảnh báo nhịp tim, hoặc làm buổi chạy kết thúc
     * @param threshold ngưỡng cảnh báo nhịp tim của buổi chạy
     */
    static boolean shouldPersist(LiveRunState live, RunTrackPoint point, boolean anchor, boolean mustKeep,
                                 int threshold, KeyframeProperties k) {
        if (anchor || mustKeep || live.getKfAt() == null) {
            return true;
        }
        PointRejectReason reason = point.getRejectReason();
        if (reason == PointRejectReason.PAUSED) {
            if (hasCoordinates(point) && !Objects.equals(live.getKfPausedSegment(), point.getSegmentIndex())) {
                return true;
            }
        } else if (reason != null && reason != PointRejectReason.GAP_ANCHOR) {
            return true;
        }
        if (TimeUtils.toEpochMilli(point.getRecordedAt()) - live.getKfAt() >= k.getMinInterval().toMillis()) {
            return true;
        }
        if (point.getHeartRate() != null && (point.getHeartRate() >= threshold || live.getKfHeartRate() == null
                || Math.abs(point.getHeartRate() - live.getKfHeartRate()) >= k.getMinHeartRateChange())) {
            return true;
        }
        if (!hasCoordinates(point) || live.getKfLat() == null || live.getKfLng() == null) {
            return false;
        }
        double meters = GeoUtils.haversineMeters(live.getKfLat(), live.getKfLng(), point.getLatitude(), point.getLongitude());
        if (meters >= k.getMinDistanceM()) {
            return true;
        }
        if (live.getKfHeading() != null && meters >= k.getHeadingMinDistanceM()) {
            double heading = bearing(live.getKfLat(), live.getKfLng(), point.getLatitude(), point.getLongitude());
            return angleBetween(heading, live.getKfHeading()) > k.getMinHeadingChangeDeg();
        }
        return false;
    }

    // Điểm vừa được lưu thành điểm mốc mới. Mốc đầu đoạn không nối với đoạn trước nên chưa có hướng
    static void remember(LiveRunState live, RunTrackPoint point, boolean anchor, KeyframeProperties k) {
        live.setKfAt(TimeUtils.toEpochMilli(point.getRecordedAt()));
        if (point.getHeartRate() != null) {
            live.setKfHeartRate((int) point.getHeartRate());
        }
        if (!hasCoordinates(point)) {
            return;
        }
        if (point.getRejectReason() == PointRejectReason.PAUSED) {
            live.setKfPausedSegment(point.getSegmentIndex());
        }
        // Vị trí và hướng mốc chỉ theo điểm được chấp nhận (điểm JUMP / NOISE / tạm dừng không phải đường đã chạy)
        if (!point.isAccepted()) {
            return;
        }
        if (anchor) {
            live.setKfHeading(null);
        } else if (live.getKfLat() != null && live.getKfLng() != null) {
            double meters = GeoUtils.haversineMeters(live.getKfLat(), live.getKfLng(), point.getLatitude(), point.getLongitude());
            if (meters >= k.getHeadingMinDistanceM()) {
                live.setKfHeading(bearing(live.getKfLat(), live.getKfLng(), point.getLatitude(), point.getLongitude()));
            }
        }
        live.setKfLat(point.getLatitude());
        live.setKfLng(point.getLongitude());
    }

    // Hướng ban đầu (độ, 0 = bắc, theo chiều kim đồng hồ)
    static double bearing(double lat1, double lng1, double lat2, double lng2) {
        double p1 = Math.toRadians(lat1);
        double p2 = Math.toRadians(lat2);
        double dl = Math.toRadians(lng2 - lng1);
        double y = Math.sin(dl) * Math.cos(p2);
        double x = Math.cos(p1) * Math.sin(p2) - Math.sin(p1) * Math.cos(p2) * Math.cos(dl);
        return (Math.toDegrees(Math.atan2(y, x)) + 360) % 360;
    }

    static double angleBetween(double a, double b) {
        double d = Math.abs(a - b) % 360;
        return d > 180 ? 360 - d : d;
    }

    private static boolean hasCoordinates(RunTrackPoint p) {
        return p.getLatitude() != null && p.getLongitude() != null;
    }
}
