package DoAn2026.RunningService.Mapper;

import DoAn2026.RunningService.Dto.Response.LatLng;
import DoAn2026.RunningService.Dto.Realtime.LiveRunUpdate;
import DoAn2026.RunningService.Dto.Response.RunDetailResponse;
import DoAn2026.RunningService.Dto.Response.RunRatingResponse;
import DoAn2026.RunningService.Dto.Response.RunSessionResponse;
import DoAn2026.RunningService.Dto.Response.RunSummaryResponse;
import DoAn2026.RunningService.Dto.Response.SplitResponse;
import DoAn2026.RunningService.Dto.Response.StatusLogResponse;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Entity.RunSplit;
import DoAn2026.RunningService.Entity.RunStatusLog;

import DoAn2026.RunningService.Utils.GeoJsonUtils;
import DoAn2026.RunningService.Utils.RunMetrics;
import java.time.LocalDateTime;
import java.util.List;

public final class RunMapper {
    private RunMapper() {}

    public static RunSummaryResponse toSummary(Run run, LocalDateTime now) {
        return fillSummary(RunSummaryResponse.builder(), run, now).build();
    }

    public static RunDetailResponse toDetail(Run run, List<RunSplit> splits, List<RunStatusLog> logs,
                                             RunRatingResponse rating, LocalDateTime now) {
        return fillSummary(RunDetailResponse.builder(), run, now)
                .routeGeometry(GeoJsonUtils.toGeoJson(run.getRouteGeom()))
                .trackGeometry(GeoJsonUtils.toGeoJson(run.getTrackGeom()))
                .splits(splits.stream().map(RunMapper::toSplit).toList())
                .statusTimeline(logs.stream().map(RunMapper::toStatusLog).toList())
                .rating(rating)
                .build();
    }

    public static RunSessionResponse toSession(Run run, LiveRunUpdate live, List<LatLng> track) {
        return RunSessionResponse.builder()
                .id(run.getId())
                .status(run.getStatus())
                .routeId(run.getRouteId())
                .routeType(run.getRouteType())
                .routeDistanceMeters(run.getRouteDistanceM())
                .routeGeometry(GeoJsonUtils.toGeoJson(run.getRouteGeom()))
                .routeEnd(new LatLng(run.getRouteEndLat(), run.getRouteEndLng()))
                .startedAt(run.getStartedAt())
                .live(live)
                .track(track)
                .build();
    }

    public static SplitResponse toSplit(RunSplit split) {
        return SplitResponse.builder()
                .kmIndex(split.getKmIndex())
                .durationSeconds(split.getDurationSeconds())
                .averageHeartRate(split.getAverageHeartRate() == null ? null : (int) split.getAverageHeartRate())
                .build();
    }

    public static StatusLogResponse toStatusLog(RunStatusLog log) {
        return StatusLogResponse.builder()
                .fromStatus(log.getFromStatus())
                .toStatus(log.getToStatus())
                .reason(log.getReason())
                .at(log.getCreatedAt())
                .build();
    }

    private static <B extends RunSummaryResponse.RunSummaryResponseBuilder<?, ?>> B fillSummary(B builder, Run run,
                                                                                            LocalDateTime now) {
        double active = run.activeDuration(run.getFinishedAt() != null ? run.getFinishedAt() : now).toMillis() / 1000.0;
        builder.id(run.getId())
                .status(run.getStatus())
                .finishReason(run.getFinishReason())
                .counted(Boolean.TRUE.equals(run.getCounted()))
                .startedAt(run.getStartedAt())
                .finishedAt(run.getFinishedAt())
                .activeDurationSeconds((long) active)
                .distanceMeters(RunMetrics.round(run.getDistanceM(), 1))
                .averageSpeedKmh(RunMetrics.averageSpeedKmh(run.getDistanceM(), active))
                .averagePaceSecondsPerKm(RunMetrics.averagePace(run.getDistanceM(), active))
                .maxSpeedKmh(RunMetrics.round(run.getMaxSpeedKmh(), 2))
                .calories(RunMetrics.round(run.getCalories(), 1))
                .averageHeartRate(run.averageHeartRate())
                .maxHeartRate(run.getMaxHeartRate() == null ? null : (int) run.getMaxHeartRate())
                .completionRatio(run.getCompletionRatio())
                .routeType(run.getRouteType())
                .routeId(run.getRouteId())
                .integrityStatus(run.getIntegrityStatus())
                .integrityReasons(run.integrityReasonList());
        return builder;
    }
}
