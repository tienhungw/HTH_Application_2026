package DoAn2026.RunningService.Utils;

import DoAn2026.RunningService.Entity.RunTrackPoint;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.io.WKTWriter;
import org.locationtech.jts.simplify.TopologyPreservingSimplifier;

import java.util.Comparator;
import java.util.List;

/**
 * Đường đã chạy lúc kết thúc: các điểm được chấp nhận có tọa độ theo thời gian (như ST_MakeLine trước đây), đơn giản hóa
 * Douglas–Peucker giữ hình (TopologyPreservingSimplifier) với sai số tính bằng mét. Tọa độ là độ (EPSG:4326): sai số đổi
 * sang độ theo vĩ độ (1 độ ≈ 111 195 m); theo kinh độ một độ ngắn hơn (cos vĩ độ) nên sai số thực tế còn nhỏ hơn — an
 * toàn cho hình dạng đường.
 */
public final class TrackGeometry {
    private TrackGeometry() {}

    private static final double METERS_PER_DEGREE = 111_195.0;

    /**
     * @return LineString đã đơn giản hóa, null nếu ít hơn 2 điểm (như trước)
     */
    public static LineString build(List<RunTrackPoint> points, double toleranceM) {
        Coordinate[] coordinates = points.stream()
                .filter(p -> p.isAccepted() && p.getLatitude() != null && p.getLongitude() != null)
                .sorted(Comparator.comparing(RunTrackPoint::getRecordedAt))
                .map(p -> new Coordinate(p.getLongitude(), p.getLatitude()))
                .toArray(Coordinate[]::new);
        if (coordinates.length < 2) {
            return null;
        }
        LineString line = GeoJsonUtils.FACTORY.createLineString(coordinates);
        if (toleranceM <= 0) {
            return line;
        }
        Geometry simplified = TopologyPreservingSimplifier.simplify(line, toleranceM / METERS_PER_DEGREE);
        return simplified instanceof LineString ls && ls.getNumPoints() >= 2 ? ls : line;
    }

    public static String toWkt(LineString line) {
        return line == null ? null : new WKTWriter().write(line);
    }
}
