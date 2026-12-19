package DoAn2026.RunningService;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Enums.RouteType;
import DoAn2026.RunningService.Enums.RunStatus;
import DoAn2026.RunningService.Service.TrackBuffer;
import DoAn2026.RunningService.Utils.GeoJsonUtils;
import java.util.UUID;
import org.locationtech.jts.geom.Coordinate;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Dữ liệu mẫu dùng chung cho test.
 */
public final class TestRuns {
    private TestRuns() {}

    public static final String USER = "aaaaaaaa-0000-0000-0000-000000000001";
    public static final String DEVICE = "dddddddd-0000-0000-0000-000000000001";
    public static final LocalDateTime T0 = TimeUtils.parse("2026-11-01T00:00:00Z");
    // Điểm xuất phát (cũng là đích của tuyến vòng)
    public static final double LAT = 20.9365631;
    public static final double LNG = 105.7014037;
    // 1 m theo vĩ độ ≈ 1 / 111 195 độ
    public static final double DEG_PER_M = 1.0 / 111_195.0;

    public static Run running(RouteType type, int routeDistanceM, double endLat, double endLng) {
        return Run.builder()
                .id(UUID.randomUUID().toString())
                .userId(USER)
                .deviceId(DEVICE)
                .routeId(UUID.randomUUID().toString())
                .routeRequestId(UUID.randomUUID().toString())
                .routeType(type)
                .routeDistanceM(routeDistanceM)
                .routeGeom(GeoJsonUtils.FACTORY.createLineString(new Coordinate[]{
                        new Coordinate(LNG, LAT), new Coordinate(endLng, endLat)}))
                .routeEndLat(endLat)
                .routeEndLng(endLng)
                .weightKg(BigDecimal.valueOf(70.0))
                .status(RunStatus.RUNNING)
                .startedAt(T0)
                .lastResumedAt(T0)
                .build();
    }

    public static Run loop(int routeDistanceM) {
        return running(RouteType.LOOP, routeDistanceM, LAT, LNG);
    }

    /**
     * Bộ đệm Redis đủ điểm "không có" (Redis mất): kết thúc buổi chạy dùng điểm trong database như trước Prompt 10 —
     * cho các test chỉ giả lập RunTrackPointRepository.
     */
    public static TrackBuffer noTrackBuffer() {
        TrackBuffer buffer = org.mockito.Mockito.mock(TrackBuffer.class);
        org.mockito.Mockito.when(buffer.read(org.mockito.ArgumentMatchers.anyString())).thenReturn(null);
        return buffer;
    }

    public static RunningProperties properties() {
        return new RunningProperties();
    }

    // Vĩ độ của điểm cách điểm xuất phát `meters` mét về phía bắc
    public static double north(double meters) {
        return LAT + meters * DEG_PER_M;
    }
}
