package DoAn2026.DeviceService.Utils;

import DoAn2026.Common.Utils.GeoUtils;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Luật IMPOSSIBLE_TRAVEL (thuần, không I/O). So vị trí mới với vị trí hợp lệ gần nhất của thiết bị:
 * xa hơn minDistanceM VÀ tốc độ suy ra lớn hơn maxSpeedKmh thì là "nhảy". Một điểm nhảy chưa đủ: chỉ xác nhận khi
 * bản tin kế tiếp cũng nằm ở vị trí mới (cách điểm nhảy dưới confirmRadiusM). Điểm GPS lỗi nhảy xa rồi quay lại
 * vị trí cũ thì bị bỏ, không báo.
 */
public final class TravelCheck {
    private TravelCheck() {}

    public enum Action {
        // Vị trí bình thường: thành vị trí hợp lệ gần nhất, bỏ ứng viên (nếu có)
        ACCEPT,
        // Nhảy lần đầu: giữ làm ứng viên, chưa đổi vị trí hợp lệ
        PENDING,
        // Bản tin thứ hai xác nhận vị trí mới: báo bất thường, vị trí mới thành vị trí hợp lệ
        CONFIRMED
    }

    public static Outcome check(Fix last, Fix candidate, Fix current, double minDistanceM, double maxSpeedKmh,
                                double confirmRadiusM) {
        if (last == null) {
            return new Outcome(Action.ACCEPT, null, 0, 0);
        }
        double distance = distance(last, current);
        if (!isJump(last, current, distance, minDistanceM, maxSpeedKmh)) {
            return new Outcome(Action.ACCEPT, null, 0, 0);
        }
        if (candidate != null && distance(candidate, current) < confirmRadiusM
                && isJump(last, candidate, distance(last, candidate), minDistanceM, maxSpeedKmh)) {
            double jump = distance(last, candidate);
            return new Outcome(Action.CONFIRMED, candidate, jump, speedKmh(last, candidate, jump));
        }
        return new Outcome(Action.PENDING, null, 0, 0);
    }

    static boolean isJump(Fix from, Fix to, double distance, double minDistanceM, double maxSpeedKmh) {
        return distance > minDistanceM && speedKmh(from, to, distance) > maxSpeedKmh;
    }

    // Thời gian tối thiểu 1 giây: bản tin cùng giây hoặc lệch thứ tự không làm chia cho 0
    static double speedKmh(Fix from, Fix to, double distance) {
        double seconds = Math.max(1.0, Duration.between(from.getAt(), to.getAt()).toMillis() / 1000.0);
        return distance / seconds * 3.6;
    }

    static double distance(Fix a, Fix b) {
        return GeoUtils.haversineMeters(a.getLat(), a.getLng(), b.getLat(), b.getLng());
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Fix {
        private double lat;
        private double lng;
        private LocalDateTime at;
    }

    @Getter
    @AllArgsConstructor
    public static class Outcome {
        private final Action action;
        // CONFIRMED: điểm đầu tiên ở vị trí mới (ứng viên đã được xác nhận)
        private final Fix confirmedFix;
        private final double distanceMeters;
        private final double speedKmh;
    }
}
