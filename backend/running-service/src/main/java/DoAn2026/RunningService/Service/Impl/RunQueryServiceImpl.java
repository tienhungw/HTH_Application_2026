package DoAn2026.RunningService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Enums.RunIntegrityStatus;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import DoAn2026.RunningService.Dto.Request.RunHistoryQuery;
import DoAn2026.RunningService.Dto.Response.AdminRunStatisticsResponse;
import DoAn2026.RunningService.Dto.Response.HeartRateAlertSummary;
import DoAn2026.RunningService.Dto.Response.HeartRateSampleResponse;
import DoAn2026.RunningService.Dto.Response.HeartRateSeriesResponse;
import DoAn2026.RunningService.Dto.Response.HomeSummaryResponse;
import DoAn2026.RunningService.Dto.Response.LastRunResponse;
import DoAn2026.RunningService.Dto.Response.PaceProfileResponse;
import DoAn2026.RunningService.Dto.Response.RunDetailResponse;
import DoAn2026.RunningService.Dto.Response.RunStatisticsResponse;
import DoAn2026.RunningService.Dto.Response.RunSummaryResponse;
import DoAn2026.RunningService.Dto.Response.ShareSummaryResponse;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Entity.RunTrackPoint;
import DoAn2026.RunningService.Enums.AlertOutcome;
import DoAn2026.RunningService.Enums.FinishReason;
import DoAn2026.RunningService.Enums.IntegrityReason;
import DoAn2026.RunningService.Enums.RunStatus;
import DoAn2026.RunningService.Enums.SosSource;
import DoAn2026.RunningService.Enums.StatisticsPeriod;
import DoAn2026.RunningService.Exception.RunningErrorCode;
import DoAn2026.RunningService.Mapper.RunMapper;
import DoAn2026.RunningService.Mapper.RunRatingMapper;
import DoAn2026.RunningService.Repository.HeartRateAlertRepository;
import DoAn2026.RunningService.Repository.RunHeartRateSeriesRepository;
import DoAn2026.RunningService.Repository.RunIntegrityFlagRepository;
import DoAn2026.RunningService.Repository.RunRatingRepository;
import DoAn2026.RunningService.Repository.RunRepository.PaceSample;
import DoAn2026.RunningService.Repository.RunRepository;
import DoAn2026.RunningService.Repository.RunSpecifications;
import DoAn2026.RunningService.Repository.RunSplitRepository;
import DoAn2026.RunningService.Repository.RunStatisticsRepository.BucketRow;
import DoAn2026.RunningService.Repository.RunStatisticsRepository.LabelCount;
import DoAn2026.RunningService.Repository.RunStatisticsRepository.RatingCount;
import DoAn2026.RunningService.Repository.RunStatisticsRepository.Totals;
import DoAn2026.RunningService.Repository.RunStatisticsRepository;
import DoAn2026.RunningService.Repository.RunStatusLogRepository;
import DoAn2026.RunningService.Repository.RunTrackPointRepository;
import DoAn2026.RunningService.Service.RunQueryService;
import DoAn2026.RunningService.Utils.GeoJsonUtils;
import DoAn2026.RunningService.Utils.PolylineEncoder;
import DoAn2026.RunningService.Utils.RunMetrics;
import DoAn2026.RunningService.Utils.StatisticsPeriods.Range;
import DoAn2026.RunningService.Utils.StatisticsPeriods;
import lombok.RequiredArgsConstructor;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.LineString;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class RunQueryServiceImpl implements RunQueryService {

    private static final int ADMIN_DAYS = 30;
    private static final String OPEN_ALERT = "OPEN";

    private final RunRepository runRepository;
    private final RunTrackPointRepository pointRepository;
    private final RunHeartRateSeriesRepository seriesRepository;
    private final HeartRateAlertRepository alertRepository;
    private final RunStatisticsRepository statisticsRepository;
    private final RunningProperties properties;
    private final Clock clock;
    private final RunIntegrityFlagRepository flagRepository;
    private final RunSplitRepository splitRepository;
    private final RunStatusLogRepository statusLogRepository;
    private final RunRatingRepository ratingRepository;
    // Chỉ dùng buổi đủ dài để tốc độ phản ánh thói quen (buổi vài trăm mét lệch nhiều)
    private static final double PACE_MIN_DISTANCE_M = 1000;
    private static final int PACE_SAMPLE_LIMIT = 10;

    @Override
    @Transactional(readOnly = true)
    public HeartRateSeriesResponse heartRateSeries(String userId, String runId) {
        Run run = runRepository.findById(runId)
                .filter(r -> r.getUserId().equals(userId) && r.getStatus() != RunStatus.DISCARDED)
                .orElseThrow(() -> new AppException(RunningErrorCode.RUN_NOT_FOUND));
        // Chuỗi rút gọn lưu lúc kết thúc (mỗi heart-rate-series-interval một mẫu); buổi cũ chưa có thì đọc điểm như trước.
        // Trung bình, tối đa luôn từ runs (tính trên mọi mẫu lúc đang chạy)
        List<HeartRateSampleResponse> samples = seriesRepository.findById(runId)
                .map(series -> downsample(series.getSamples().stream()
                        .map(v -> new HeartRateSampleResponse(v[0], (int) v[1])).toList(),
                        properties.getHeartRateSeriesMaxPoints()))
                .orElseGet(() -> downsample(run.getStartedAt(),
                        pointRepository.findByRunIdAndHeartRateIsNotNullOrderByRecordedAtAscIdAsc(runId),
                        properties.getHeartRateSeriesMaxPoints()));
        return HeartRateSeriesResponse.builder()
                .threshold(run.getHrAlertThreshold())
                .average(run.averageHeartRate())
                .max(run.getMaxHeartRate() == null ? null : (int) run.getMaxHeartRate())
                .samples(samples)
                .alerts(alertRepository.findByRunIdOrderByStartedAtAsc(runId).stream()
                        .map(a -> HeartRateAlertSummary.builder()
                                .alertId(a.getId())
                                .attempt(a.getAttempt())
                                .heartRate(a.getHeartRate())
                                .startedAt(a.getStartedAt())
                                .outcome(a.getOutcome())
                                .build())
                        .toList())
                .build();
    }

    /**
     * Nhiều hơn maxPoints mẫu thì chia trục thời gian thành các nhóm bằng nhau và lấy trung bình mỗi nhóm
     * (giữ hình dạng biểu đồ, app không phải vẽ hàng nghìn điểm).
     */
    static List<HeartRateSampleResponse> downsample(LocalDateTime startedAt, List<RunTrackPoint> points, int maxPoints) {
        return downsample(points.stream().map(p -> new HeartRateSampleResponse(
                Math.max(0, Duration.between(startedAt, p.getRecordedAt()).toSeconds()), p.getHeartRate())).toList(),
                maxPoints);
    }

    static List<HeartRateSampleResponse> downsample(List<HeartRateSampleResponse> input, int maxPoints) {
        List<HeartRateSampleResponse> samples = new ArrayList<>();
        if (input.isEmpty()) {
            return samples;
        }
        long[] t = new long[input.size()];
        for (int i = 0; i < t.length; i++) {
            t[i] = input.get(i).getT();
        }
        if (input.size() <= maxPoints) {
            return new ArrayList<>(input);
        }
        long bucket = Math.max(1, (long) Math.ceil((t[t.length - 1] - t[0] + 1) / (double) maxPoints));
        int i = 0;
        while (i < t.length) {
            long key = (t[i] - t[0]) / bucket;
            long sumT = 0;
            long sumBpm = 0;
            int count = 0;
            for (; i < t.length && (t[i] - t[0]) / bucket == key; i++) {
                sumT += t[i];
                sumBpm += input.get(i).getBpm();
                count++;
            }
            samples.add(new HeartRateSampleResponse(Math.round((double) sumT / count),
                    (int) Math.round((double) sumBpm / count)));
        }
        return samples;
    }

    @Override
    @Transactional(readOnly = true)
    public HomeSummaryResponse home(String userId) {
        LocalDateTime now = TimeUtils.now(clock);
        LocalDate monday = StatisticsPeriods.today(now).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        Totals all = statisticsRepository.userTotalsSince(userId, TimeUtils.EPOCH);
        Totals week = statisticsRepository.userTotalsSince(userId, monday.atStartOfDay());
        LastRunResponse lastRun = runRepository
                .findFirstByUserIdAndStatusAndCountedTrueOrderByStartedAtDesc(userId, RunStatus.FINISHED)
                .map(run -> lastRun(run, now))
                .orElse(null);
        return HomeSummaryResponse.builder()
                .totalDistanceMeters(RunMetrics.round(all.getDistanceM(), 1))
                .totalRuns(all.getRunCount())
                .thisWeekDistanceMeters(RunMetrics.round(week.getDistanceM(), 1))
                .lastRun(lastRun)
                .build();
    }

    private LastRunResponse lastRun(Run run, LocalDateTime now) {
        RunSummaryResponse summary = RunMapper.toSummary(run, now);
        LineString line = run.getTrackGeom() != null ? run.getTrackGeom() : run.getRouteGeom();
        LineString preview = line.getNumPoints() <= properties.getHomeTrackMaxPoints() ? line
                : GeoJsonUtils.FACTORY.createLineString(GeoJsonUtils.sample(List.of(line.getCoordinates()),
                        properties.getHomeTrackMaxPoints()).toArray(new Coordinate[0]));
        return LastRunResponse.builder()
                .id(summary.getId()).status(summary.getStatus()).finishReason(summary.getFinishReason())
                .counted(summary.isCounted()).startedAt(summary.getStartedAt()).finishedAt(summary.getFinishedAt())
                .activeDurationSeconds(summary.getActiveDurationSeconds()).distanceMeters(summary.getDistanceMeters())
                .averageSpeedKmh(summary.getAverageSpeedKmh()).averagePaceSecondsPerKm(summary.getAveragePaceSecondsPerKm())
                .maxSpeedKmh(summary.getMaxSpeedKmh()).calories(summary.getCalories())
                .averageHeartRate(summary.getAverageHeartRate()).maxHeartRate(summary.getMaxHeartRate())
                .completionRatio(summary.getCompletionRatio()).routeType(summary.getRouteType())
                .routeId(summary.getRouteId())
                .trackPreview(GeoJsonUtils.toGeoJson(preview))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public RunStatisticsResponse statistics(String userId, String periodValue, LocalDate date) {
        StatisticsPeriod period = parsePeriod(periodValue);
        LocalDate today = StatisticsPeriods.today(TimeUtils.now(clock));
        LocalDate day = date == null ? today : date;
        if (day.isAfter(today)) {
            throw new AppException(RunningErrorCode.INVALID_PERIOD);
        }
        LocalDate firstRun = null;
        if (period == StatisticsPeriod.ALL) {
            Instant first = statisticsRepository.firstCountedRunAt(userId);
            firstRun = first == null ? null : StatisticsPeriods.today(TimeUtils.fromInstant(first));
        }
        Range range = StatisticsPeriods.of(period, day, firstRun);
        List<BucketRow> rows = statisticsRepository.userBuckets(userId, range.from(), range.to(), range.sqlUnit(),
                range.sqlFormat());
        return summarize(range, rows);
    }

    // Gộp các ô thành số liệu cả khoảng (một truy vấn duy nhất cho cả biểu đồ lẫn tổng)
    static RunStatisticsResponse summarize(Range range, List<BucketRow> rows) {
        long runs = 0;
        double distance = 0;
        long activeMs = 0;
        double calories = 0;
        double longest = 0;
        Double bestPace = null;
        for (BucketRow row : rows) {
            runs += row.getRunCount();
            distance += row.getDistanceM();
            activeMs += row.getActiveDurationMs();
            calories += row.getCalories();
            longest = Math.max(longest, row.getLongestM());
            if (row.getBestPaceSecondsPerKm() != null && (bestPace == null || row.getBestPaceSecondsPerKm() < bestPace)) {
                bestPace = row.getBestPaceSecondsPerKm();
            }
        }
        double activeSeconds = activeMs / 1000.0;
        return RunStatisticsResponse.builder()
                .period(range.getPeriod())
                .from(range.from())
                .to(range.to())
                .runCount(runs)
                .distanceMeters(RunMetrics.round(distance, 1))
                .activeDurationSeconds((long) activeSeconds)
                .calories(RunMetrics.round(calories, 1))
                .averageSpeedKmh(activeSeconds > 0 ? RunMetrics.round(distance / activeSeconds * 3.6, 2) : null)
                .bestPaceSecondsPerKm(bestPace == null ? null : (int) Math.round(bestPace))
                .longestRunMeters(RunMetrics.round(longest, 1))
                .buckets(StatisticsPeriods.fill(range.labels(), rows))
                .build();
    }

    private static StatisticsPeriod parsePeriod(String value) {
        try {
            return value == null ? StatisticsPeriod.WEEK : StatisticsPeriod.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new AppException(RunningErrorCode.INVALID_PERIOD);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public AdminRunStatisticsResponse adminStatistics() {
        LocalDateTime now = TimeUtils.now(clock);
        LocalDate today = StatisticsPeriods.today(now);
        LocalDate start = today.minusDays(ADMIN_DAYS - 1L);
        LocalDateTime since = start.atStartOfDay();
        Range days = new Range(StatisticsPeriod.MONTH, start, today.plusDays(1), true);
        var totals = statisticsRepository.adminTotals();

        Map<String, Long> reasons = zeroMap(FinishReason.values());
        statisticsRepository.finishReasons().forEach(r -> reasons.put(r.getLabel(), r.getCount()));
        Map<String, Long> outcomes = zeroMap(AlertOutcome.values());
        outcomes.put(OPEN_ALERT, 0L);
        for (LabelCount row : statisticsRepository.alertOutcomesSince(since)) {
            outcomes.put(row.getLabel() == null ? OPEN_ALERT : row.getLabel(), row.getCount());
        }
        Map<String, Long> sos = zeroMap(SosSource.values());
        statisticsRepository.sosSourcesSince(since).forEach(r -> sos.put(r.getLabel(), r.getCount()));
        Map<Integer, Long> ratings = new LinkedHashMap<>();
        for (int i = 1; i <= 5; i++) {
            ratings.put(i, 0L);
        }
        long ratingCount = 0;
        long ratingSum = 0;
        for (RatingCount row : statisticsRepository.ratingDistribution()) {
            ratings.put(row.getLabel(), row.getCount());
            ratingCount += row.getCount();
            ratingSum += (long) row.getLabel() * row.getCount();
        }
        Map<String, Long> flagged = zeroMap(IntegrityReason.values());
        flagRepository.countRunsByReasonSince(since).forEach(r -> flagged.put(r.getReason().name(), r.getTotal()));
        return AdminRunStatisticsResponse.builder()
                .flaggedRunsLast30Days(runRepository.countByIntegrityStatusNotAndStartedAtGreaterThanEqual(
                        RunIntegrityStatus.CLEAN, since))
                .flaggedRunsByReasonLast30Days(flagged)
                .totalRuns(totals.getTotalRuns())
                .countedRuns(totals.getCountedRuns())
                .totalDistanceMeters(RunMetrics.round(totals.getTotalDistanceM(), 1))
                .activeRunsNow(totals.getActiveRuns())
                .finishReasons(reasons)
                .runsLast30Days(StatisticsPeriods.fill(days.labels(), statisticsRepository.adminDailyRuns(days.from(), days.to())))
                .heartRateAlertsLast30Days(outcomes.values().stream().mapToLong(Long::longValue).sum())
                .alertOutcomesLast30Days(outcomes)
                .sosLast30Days(sos.values().stream().mapToLong(Long::longValue).sum())
                .sosSourcesLast30Days(sos)
                .averageRating(ratingCount == 0 ? null : RunMetrics.round((double) ratingSum / ratingCount, 2))
                .ratingDistribution(ratings)
                .build();
    }

    private static Map<String, Long> zeroMap(Enum<?>[] values) {
        Map<String, Long> map = new LinkedHashMap<>();
        for (Enum<?> value : values) {
            map.put(value.name(), 0L);
        }
        return map;
    }

    // ---------- Lịch sử, chi tiết buổi chạy ----------

    @Override
    @Transactional(readOnly = true)
    public PageResponse<RunSummaryResponse> list(String userId, RunHistoryQuery query) {
        PageRequest page = PageRequest.of(query.getPage(), query.getSize(),
                Sort.by(Sort.Order.desc("startedAt"), Sort.Order.desc("id")));
        LocalDateTime now = TimeUtils.now(clock);
        // withTrack: trả LastRunResponse (RunSummaryResponse + trackPreview rút gọn) để app vẽ bản đồ nhỏ mỗi dòng
        return PageResponse.from(runRepository.findAll(
                        RunSpecifications.finishedOf(userId, query.getFrom(), query.getTo()), page))
                .map(run -> query.isWithTrack() ? lastRun(run, now) : RunMapper.toSummary(run, now));
    }

    @Override
    @Transactional(readOnly = true)
    public RunDetailResponse detail(String userId, String runId) {
        // Buổi của người khác, đang chạy hay đã hủy đều trả RUN_NOT_FOUND: không lộ là buổi đó có tồn tại
        Run run = runRepository.findByIdAndUserIdAndStatus(runId, userId, RunStatus.FINISHED)
                .orElseThrow(() -> new AppException(RunningErrorCode.RUN_NOT_FOUND));
        return RunMapper.toDetail(run, splitRepository.findByRunIdOrderByKmIndexAsc(runId),
                statusLogRepository.findByRunIdOrderByCreatedAtAscIdAsc(runId),
                ratingRepository.findById(runId).map(r -> RunRatingMapper.toResponse(r, run, properties)).orElse(null),
                TimeUtils.now(clock));
    }

    // ---------- API nội bộ: tóm tắt chia sẻ (social), hồ sơ tốc độ (route) ----------

    @Override
    @Transactional(readOnly = true)
    public ShareSummaryResponse shareSummary(String runId, String requesterId) {
        // Chỉ chủ buổi chạy mới chia sẻ được dữ liệu vị trí của mình
        Run run = runRepository.findByIdAndUserIdAndStatus(runId, requesterId, RunStatus.FINISHED)
                .orElseThrow(() -> new AppException(RunningErrorCode.RUN_NOT_FOUND));
        long seconds = run.getActiveDurationMs() / 1000;
        var line = run.getTrackGeom() != null ? run.getTrackGeom() : run.getRouteGeom();
        return ShareSummaryResponse.builder()
                .runId(run.getId())
                .ownerId(run.getUserId())
                .distanceMeters(Math.round(run.getDistanceM()))
                .durationSeconds(seconds)
                .averagePaceSecondsPerKm(RunMetrics.averagePace(run.getDistanceM(), seconds))
                .startedAt(run.getStartedAt())
                .polyline(PolylineEncoder.encodeWithin(line, properties.getMaxSharePolylineLength()))
                .build();
    }

    /**
     * Tốc độ trung bình có trọng số theo thời gian chạy = tổng quãng đường / tổng thời gian chạy.
     */
    @Override
    @Transactional(readOnly = true)
    public PaceProfileResponse paceProfile(String userId) {
        List<PaceSample> samples = runRepository.findPaceSamples(userId, PACE_MIN_DISTANCE_M, PACE_SAMPLE_LIMIT);
        double meters = samples.stream().mapToDouble(PaceSample::getDistanceM).sum();
        double seconds = samples.stream().mapToLong(PaceSample::getActiveDurationMs).sum() / 1000.0;
        Double speed = samples.isEmpty() || seconds <= 0 ? null : RunMetrics.round(meters / seconds * 3.6, 2);
        return PaceProfileResponse.builder()
                .averageSpeedKmh(speed)
                .sampleSize(speed == null ? 0 : samples.size())
                .build();
    }
}
