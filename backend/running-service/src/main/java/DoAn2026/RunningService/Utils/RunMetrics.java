package DoAn2026.RunningService.Utils;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Utils.GeoUtils;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import DoAn2026.RunningService.Dto.Realtime.HeartRateAlertInfo;
import DoAn2026.RunningService.Dto.Realtime.LiveRunUpdate;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Enums.AlertPhase;
import DoAn2026.RunningService.Service.HeartRateState;
import DoAn2026.RunningService.Service.LiveRunState;
import DoAn2026.RunningService.Service.LiveRunState.WindowPoint;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Số liệu hiển thị khi đang chạy. Backend tính, app chỉ hiển thị.
 */
public final class RunMetrics {
    private RunMetrics() {}

    private static final double MIN_ACTIVE_SECONDS_FOR_SPEED = 5;
    private static final double MIN_DISTANCE_FOR_PACE_M = 50;
    private static final double MIN_WINDOW_DISTANCE_M = 10;

    public static LiveRunUpdate live(Run run, LiveRunState live, LocalDateTime now, RunningProperties properties) {
        double active = run.activeDuration(now).toMillis() / 1000.0;
        double distance = run.getDistanceM();
        Double toFinish = distanceToFinish(run);
        Double currentSpeed = null;
        Integer currentPace = null;
        double[] window = windowDistanceAndSeconds(live == null ? List.of() : live.getWindow(),
                properties.getPaceWindow().toMillis());
        if (window != null) {
            currentSpeed = round(window[0] / window[1] * 3.6, 2);
            currentPace = (int) Math.round(window[1] / (window[0] / 1000.0));
        }
        return LiveRunUpdate.builder()
                .runId(run.getId())
                .status(run.getStatus())
                .latitude(run.getLastLat())
                .longitude(run.getLastLng())
                .distanceMeters(round(distance, 1))
                .activeDurationSeconds((long) active)
                .averageSpeedKmh(averageSpeedKmh(distance, active))
                .averagePaceSecondsPerKm(averagePace(distance, active))
                .currentSpeedKmh(currentSpeed)
                .currentPaceSecondsPerKm(currentPace)
                .calories(round(run.getCalories(), 1))
                .heartRate(live == null ? null : live.getCurrentHeartRate())
                .remainingMeters(round(Math.max(0, run.getRouteDistanceM() - distance), 1))
                .progress(round(progress(run), 4))
                .distanceToFinishMeters(toFinish == null ? null : round(toFinish, 1))
                .deviceConnected(live == null || live.isDeviceConnected())
                .heartRateThreshold((int) run.getHrAlertThreshold())
                .alertPhase(AlertPhase.MONITORING)
                .serverTime(now)
                .integrityStatus(run.getIntegrityStatus())
                .build();
    }

    // Trạng thái cảnh báo nhịp tim: app mở lại giữa lúc đang cảnh báo vẫn hiện đúng nút "Tắt"
    public static LiveRunUpdate applyHeartRate(LiveRunUpdate update, HeartRateState state, RunningProperties properties) {
        if (state == null) {
            return update;
        }
        update.setAlertPhase(state.getPhase());
        update.setConsecutiveMisses(state.getMisses());
        if (state.getPhase() == AlertPhase.ALERTING && state.getAlertId() != null && state.getDeadline() != null) {
            update.setHeartRateAlert(HeartRateAlertInfo.builder()
                    .alertId(state.getAlertId())
                    .attempt(Math.min(state.getMisses() + 1, properties.getHeartRate().getMaxConsecutiveMisses()))
                    .deadline(TimeUtils.fromEpochMilli(state.getDeadline()))
                    .build());
        }
        return update;
    }

    public static double averageSpeedKmh(double distanceM, double activeSeconds) {
        return activeSeconds < MIN_ACTIVE_SECONDS_FOR_SPEED ? 0 : round(distanceM / activeSeconds * 3.6, 2);
    }

    public static Integer averagePace(double distanceM, double activeSeconds) {
        return distanceM < MIN_DISTANCE_FOR_PACE_M ? null : (int) Math.round(activeSeconds / (distanceM / 1000.0));
    }

    public static double progress(Run run) {
        return Math.min(1.0, run.getDistanceM() / run.getRouteDistanceM());
    }

    // Tỉ lệ thật (có thể > 1): điều kiện "đã chạy ≥ 100% quãng đường" của bán kính dự phòng
    public static double rawProgress(Run run) {
        return run.getDistanceM() / run.getRouteDistanceM();
    }

    public static Double distanceToFinish(Run run) {
        if (run.getLastLat() == null || run.getLastLng() == null) {
            return null;
        }
        return GeoUtils.haversineMeters(run.getLastLat(), run.getLastLng(), run.getRouteEndLat(), run.getRouteEndLng());
    }

    /**
     * Tới đích: trong arrival-radius và đã chạy ≥ arrival-min-progress, hoặc trong bán kính dự phòng và đã chạy
     * đủ 100% (GPS trong phố lệch 5–15 m). Bắt buộc xét progress vì tuyến vòng có điểm xuất phát chính là đích.
     */
    public static boolean arrived(Double distanceToFinishM, double rawProgress, RunningProperties properties) {
        if (distanceToFinishM == null) {
            return false;
        }
        return (distanceToFinishM <= properties.getArrivalRadiusM() && rawProgress >= properties.getArrivalMinProgress())
                || (distanceToFinishM <= properties.getArrivalFallbackRadiusM() && rawProgress >= 1.0);
    }

    /**
     * Quãng đường và thời gian giữa điểm đầu, điểm cuối của cửa sổ (các điểm trong windowMs tính tới điểm cuối).
     * Null khi cửa sổ < 2 điểm hoặc quãng đường < 10 m.
     */
    static double[] windowDistanceAndSeconds(List<WindowPoint> window, long windowMs) {
        if (window == null || window.size() < 2) {
            return null;
        }
        WindowPoint last = window.get(window.size() - 1);
        WindowPoint first = null;
        int inWindow = 0;
        for (WindowPoint p : window) {
            if (last.getRecordedAt() - p.getRecordedAt() <= windowMs) {
                if (first == null) {
                    first = p;
                }
                inWindow++;
            }
        }
        if (first == null || inWindow < 2) {
            return null;
        }
        double distance = last.getCumulativeM() - first.getCumulativeM();
        double seconds = (last.getRecordedAt() - first.getRecordedAt()) / 1000.0;
        if (distance < MIN_WINDOW_DISTANCE_M || seconds <= 0) {
            return null;
        }
        return new double[]{distance, seconds};
    }

    public static double round(double value, int digits) {
        double scale = Math.pow(10, digits);
        return Math.round(value * scale) / scale;
    }
}
