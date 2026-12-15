package DoAn2026.Common.Utils;

/**
 * Tính toán địa lý đơn giản dùng chung (độ, mét).
 */
public final class GeoUtils {
    private GeoUtils() {}

    // Bán kính trung bình của Trái Đất (IUGG)
    public static final double EARTH_RADIUS_M = 6_371_008.8;

    public static double haversineMeters(double lat1, double lng1, double lat2, double lng2) {
        double phi1 = Math.toRadians(lat1);
        double phi2 = Math.toRadians(lat2);
        double dPhi = Math.toRadians(lat2 - lat1);
        double dLambda = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dPhi / 2) * Math.sin(dPhi / 2)
                + Math.cos(phi1) * Math.cos(phi2) * Math.sin(dLambda / 2) * Math.sin(dLambda / 2);
        return 2 * EARTH_RADIUS_M * Math.asin(Math.sqrt(Math.min(1.0, Math.max(0.0, a))));
    }
}
