package DoAn2026.RunningService.Utils;

import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.PrecisionModel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Đổi qua lại GeoJSON LineString (kinh độ trước, vĩ độ sau) và JTS LineString SRID 4326.
 */
public final class GeoJsonUtils {
    private GeoJsonUtils() {}

    public static final int WGS84 = 4326;
    public static final GeometryFactory FACTORY = new GeometryFactory(new PrecisionModel(), WGS84);

    /**
     * @return null khi GeoJSON không phải LineString hợp lệ có ít nhất 2 điểm
     */
    public static LineString toLineString(Map<String, Object> geoJson) {
        if (geoJson == null || !"LineString".equals(geoJson.get("type"))
                || !(geoJson.get("coordinates") instanceof List<?> raw) || raw.size() < 2) {
            return null;
        }
        Coordinate[] coordinates = new Coordinate[raw.size()];
        for (int i = 0; i < raw.size(); i++) {
            if (!(raw.get(i) instanceof List<?> pair) || pair.size() < 2
                    || !(pair.get(0) instanceof Number lng) || !(pair.get(1) instanceof Number lat)) {
                return null;
            }
            double x = lng.doubleValue();
            double y = lat.doubleValue();
            if (Math.abs(y) > 90 || Math.abs(x) > 180) {
                return null;
            }
            coordinates[i] = new Coordinate(x, y);
        }
        return FACTORY.createLineString(coordinates);
    }

    public static Map<String, Object> toGeoJson(LineString line) {
        if (line == null) {
            return null;
        }
        List<List<Double>> coordinates = new ArrayList<>(line.getNumPoints());
        for (Coordinate c : line.getCoordinates()) {
            coordinates.add(List.of(c.getX(), c.getY()));
        }
        Map<String, Object> geoJson = new LinkedHashMap<>();
        geoJson.put("type", "LineString");
        geoJson.put("coordinates", coordinates);
        return geoJson;
    }

    /**
     * Lấy đều tối đa maxPoints điểm, luôn giữ điểm đầu và điểm cuối (đủ để vẽ lại khi mở lại app).
     */
    public static <T> List<T> sample(List<T> points, int maxPoints) {
        if (points.size() <= maxPoints) {
            return points;
        }
        List<T> result = new ArrayList<>(maxPoints);
        double step = (points.size() - 1) / (double) (maxPoints - 1);
        for (int i = 0; i < maxPoints - 1; i++) {
            result.add(points.get((int) Math.round(i * step)));
        }
        result.add(points.get(points.size() - 1));
        return result;
    }
}
