package DoAn2026.RunningService.Utils;

import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.simplify.DouglasPeuckerSimplifier;

/**
 * Google Encoded Polyline (độ chính xác 1e-5, vĩ độ trước kinh độ) để Social lưu và app vẽ lại tuyến trong chat.
 */
public final class PolylineEncoder {
    private PolylineEncoder() {}

    // Bắt đầu rút gọn từ ~1 m rồi nhân đôi ngưỡng: giữ hình dạng tối đa trong giới hạn độ dài
    private static final double INITIAL_TOLERANCE_DEG = 1e-5;
    private static final int MAX_SIMPLIFY_ROUNDS = 30;

    public static String encode(Coordinate[] coordinates) {
        StringBuilder out = new StringBuilder();
        long prevLat = 0;
        long prevLng = 0;
        for (Coordinate c : coordinates) {
            long lat = Math.round(c.getY() * 1e5);
            long lng = Math.round(c.getX() * 1e5);
            encodeValue(lat - prevLat, out);
            encodeValue(lng - prevLng, out);
            prevLat = lat;
            prevLng = lng;
        }
        return out.toString();
    }

    /**
     * Mã hóa; quá maxLength thì rút gọn hình học (Douglas–Peucker, tăng dần ngưỡng) cho tới khi vừa.
     * Không cắt chuỗi: cắt giữa chừng làm hỏng mã hóa (mỗi điểm là độ lệch so với điểm trước).
     */
    public static String encodeWithin(LineString line, int maxLength) {
        if (line == null || line.getNumPoints() == 0) {
            return null;
        }
        String encoded = encode(line.getCoordinates());
        double tolerance = INITIAL_TOLERANCE_DEG;
        for (int round = 0; encoded.length() > maxLength && round < MAX_SIMPLIFY_ROUNDS; round++) {
            Geometry simplified = DouglasPeuckerSimplifier.simplify(line, tolerance);
            encoded = encode(simplified.getCoordinates());
            tolerance *= 2;
        }
        if (encoded.length() > maxLength) {
            // Không thể xảy ra với tọa độ hợp lệ (2 điểm đầu cuối luôn ngắn); phòng hờ thì chỉ giữ hai đầu
            Coordinate[] all = line.getCoordinates();
            encoded = encode(new Coordinate[]{all[0], all[all.length - 1]});
        }
        return encoded;
    }

    private static void encodeValue(long value, StringBuilder out) {
        long v = value < 0 ? ~(value << 1) : value << 1;
        while (v >= 0x20) {
            out.append((char) ((0x20 | (v & 0x1f)) + 63));
            v >>= 5;
        }
        out.append((char) (v + 63));
    }
}
