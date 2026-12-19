package DoAn2026.RunningService.Service;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Entity.RunTrackPoint;
import DoAn2026.RunningService.Enums.RunStatus;
import DoAn2026.RunningService.Repository.RunStatusLogRepository;
import DoAn2026.RunningService.Repository.RunTrackPointRepository;
import DoAn2026.RunningService.Service.LiveRunState.WindowPoint;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Trạng thái đang chạy trong Redis để không đọc database mỗi 2 giây. Database (runs, run_track_points) là
 * nguồn chính: thiếu key (Redis khởi động lại, hết TTL) hoặc Redis lỗi thì dựng lại từ database.
 * Không dùng lệnh GEO: chỉ cần điểm mốc gần nhất, tính khoảng cách bằng Haversine.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LiveRunStore {

    static final String LAST_LAT = "lastLat";
    static final String LAST_LNG = "lastLng";
    static final String LAST_ACCEPTED_AT = "lastAcceptedAt";
    static final String LAST_ACCEPTED_SEGMENT = "lastAcceptedSegment";
    static final String SEGMENT_INDEX = "segmentIndex";
    static final String CURRENT_HEART_RATE = "currentHeartRate";
    static final String DEVICE_CONNECTED = "deviceConnected";
    static final String KF_AT = "kfAt";
    static final String KF_LAT = "kfLat";
    static final String KF_LNG = "kfLng";
    static final String KF_HEADING = "kfHeading";
    static final String KF_HEART_RATE = "kfHeartRate";
    static final String KF_PAUSED_SEGMENT = "kfPausedSegment";
    private static final List<String> NULLABLE = List.of(LAST_LAT, LAST_LNG, LAST_ACCEPTED_AT, LAST_ACCEPTED_SEGMENT,
            CURRENT_HEART_RATE, KF_AT, KF_LAT, KF_LNG, KF_HEADING, KF_HEART_RATE, KF_PAUSED_SEGMENT);
    private static final int MAX_WINDOW_POINTS = 60;
    private static final int REBUILD_POINTS = 30;

    private final StringRedisTemplate redis;
    private final RunningProperties properties;
    private final RunTrackPointRepository pointRepository;
    private final RunStatusLogRepository statusLogRepository;

    /**
     * Đọc trạng thái; thiếu thì dựng lại từ database. Gọi trong transaction có khóa dòng buổi chạy.
     */
    public LiveRunState load(Run run) {
        try {
            Map<Object, Object> hash = redis.opsForHash().entries(RedisKeys.runningLive(run.getId()));
            if (!hash.isEmpty()) {
                List<String> window = redis.opsForList().range(RedisKeys.runningWindow(run.getId()), 0, -1);
                return fromRedis(run.getId(), hash, window == null ? List.of() : window);
            }
        } catch (Exception e) {
            log.warn("Redis unavailable while loading live state of run {}: {}", run.getId(), e.getMessage());
        }
        log.info("Rebuilding live state of run {} from database", run.getId());
        return rebuild(run);
    }

    /**
     * Ghi khi còn giữ khóa dòng buổi chạy (trong transaction): bản tin cảm biến, tạm dừng, bắt đầu. Transaction không
     * commit thì xóa key, lần sau dựng lại từ database. Xem {@link LockedRedisWrite}.
     */
    public void saveInTransaction(LiveRunState state) {
        LockedRedisWrite.write(() -> save(state), () -> {
            deleteQuietly(RedisKeys.runningLive(state.getRunId()));
            deleteQuietly(RedisKeys.runningWindow(state.getRunId()));
        });
    }

    /**
     * Hash trạng thái và cửa sổ nhịp độ ghi trong một khối MULTI/EXEC. Không ghi deviceConnected: trường đó chỉ do
     * {@link #setDeviceConnected} ghi (event device.status-changed không khóa dòng buổi chạy), nếu ghi lại giá trị đã
     * đọc thì có thể đè mất lần đổi kết nối vừa xảy ra. Thiếu trường = còn kết nối (như trước).
     */
    public void save(LiveRunState state) {
        try {
            String liveKey = RedisKeys.runningLive(state.getRunId());
            String windowKey = RedisKeys.runningWindow(state.getRunId());
            Map<String, String> hash = new HashMap<>();
            put(hash, LAST_LAT, state.getLastLat());
            put(hash, LAST_LNG, state.getLastLng());
            put(hash, LAST_ACCEPTED_AT, state.getLastAcceptedAt());
            put(hash, LAST_ACCEPTED_SEGMENT, state.getLastAcceptedSegment());
            put(hash, SEGMENT_INDEX, state.getSegmentIndex());
            put(hash, CURRENT_HEART_RATE, state.getCurrentHeartRate());
            put(hash, KF_AT, state.getKfAt());
            put(hash, KF_LAT, state.getKfLat());
            put(hash, KF_LNG, state.getKfLng());
            put(hash, KF_HEADING, state.getKfHeading());
            put(hash, KF_HEART_RATE, state.getKfHeartRate());
            put(hash, KF_PAUSED_SEGMENT, state.getKfPausedSegment());
            // Trường null phải xóa hẳn (HSET không ghi được null): ví dụ mốc cũ sau khi mất tín hiệu
            List<Object> absent = new ArrayList<>();
            for (String field : NULLABLE) {
                if (!hash.containsKey(field)) {
                    absent.add(field);
                }
            }
            List<String> window = trimWindow(state.getWindow()).stream()
                    .map(p -> p.getRecordedAt() + ":" + p.getCumulativeM()).toList();
            redis.execute(new SessionCallback<List<Object>>() {
                @Override
                @SuppressWarnings("unchecked")
                public <K, V> List<Object> execute(RedisOperations<K, V> operations) {
                    RedisOperations<String, String> ops = (RedisOperations<String, String>) operations;
                    ops.multi();
                    if (!absent.isEmpty()) {
                        ops.opsForHash().delete(liveKey, absent.toArray());
                    }
                    ops.opsForHash().putAll(liveKey, hash);
                    ops.delete(windowKey);
                    if (!window.isEmpty()) {
                        ops.opsForList().rightPushAll(windowKey, window);
                        ops.opsForList().trim(windowKey, -MAX_WINDOW_POINTS, -1);
                        ops.expire(windowKey, properties.getLiveTtl());
                    }
                    ops.expire(liveKey, properties.getLiveTtl());
                    return ops.exec();
                }
            });
        } catch (Exception e) {
            // Lần sau sẽ dựng lại từ database
            log.warn("Failed to save live state of run {}: {}", state.getRunId(), e.getMessage());
            deleteQuietly(RedisKeys.runningLive(state.getRunId()));
        }
    }

    public void setActive(String userId, String runId) {
        try {
            redis.opsForValue().set(RedisKeys.runningActive(userId), runId, properties.getLiveTtl());
        } catch (Exception e) {
            log.warn("Failed to cache active run of user {}: {}", userId, e.getMessage());
        }
    }

    public void setDeviceConnected(String runId, boolean connected) {
        try {
            String key = RedisKeys.runningLive(runId);
            if (Boolean.TRUE.equals(redis.hasKey(key))) {
                redis.opsForHash().put(key, DEVICE_CONNECTED, Boolean.toString(connected));
            }
        } catch (Exception e) {
            log.warn("Failed to update device state of run {}: {}", runId, e.getMessage());
        }
    }

    /**
     * Cho phép đẩy bản cập nhật realtime nếu đã qua live-push-interval kể từ lần đẩy trước (SET NX PX).
     */
    public boolean tryAcquirePush(String runId) {
        try {
            Boolean ok = redis.opsForValue().setIfAbsent(RedisKeys.runningLastPush(runId), "1",
                    properties.getLivePushInterval());
            return Boolean.TRUE.equals(ok);
        } catch (Exception e) {
            // Redis lỗi: vẫn đẩy (mỗi bản tin), tốn băng thông hơn nhưng app không bị đứng số
            return true;
        }
    }

    public void clear(String userId, String runId) {
        try {
            String active = redis.opsForValue().get(RedisKeys.runningActive(userId));
            List<String> keys = new ArrayList<>(List.of(RedisKeys.runningLive(runId), RedisKeys.runningWindow(runId),
                    RedisKeys.runningLastPush(runId)));
            if (active == null || active.equals(runId)) {
                keys.add(RedisKeys.runningActive(userId));
            }
            redis.delete(keys);
        } catch (Exception e) {
            log.warn("Failed to clear live state of run {}: {}", runId, e.getMessage());
        }
    }

    // Lúc bắt đầu: chưa có điểm, đoạn 0
    public LiveRunState initial(Run run) {
        return LiveRunState.builder().runId(run.getId()).segmentIndex(0).deviceConnected(true).build();
    }

    /**
     * Dựng lại từ database: đoạn hiện tại = số lần tạm dừng; điểm mốc = điểm được chấp nhận gần nhất của đoạn đó
     * trong 30 điểm cuối; cửa sổ nhịp độ = các điểm được chấp nhận của đoạn trong pace-window. Database chỉ có điểm mốc
     * (KeyframePolicy, cách nhau tối đa 10 giây / 20 m) nên cửa sổ nhịp độ thưa hơn lúc có Redis: chấp nhận được, chỉ
     * ảnh hưởng nhịp độ hiện tại tới khi đủ điểm mới. Điểm mốc trước (cho KeyframePolicy) = điểm mới nhất trong database.
     */
    LiveRunState rebuild(Run run) {
        int segment = (int) statusLogRepository.countByRunIdAndToStatus(run.getId(), RunStatus.PAUSED);
        List<RunTrackPoint> recent = pointRepository.findTop30ByRunIdOrderByRecordedAtDescIdDesc(run.getId());
        LiveRunState state = initial(run);
        state.setSegmentIndex(segment);
        if (!recent.isEmpty()) {
            RunTrackPoint latest = recent.get(0);
            state.setKfAt(TimeUtils.toEpochMilli(latest.getRecordedAt()));
            state.setKfHeartRate(latest.getHeartRate() == null ? null : (int) latest.getHeartRate());
            recent.stream().filter(p -> p.isAccepted() && p.getLatitude() != null).findFirst().ifPresent(p -> {
                state.setKfLat(p.getLatitude());
                state.setKfLng(p.getLongitude());
            });
        }
        recent.stream().filter(p -> p.getHeartRate() != null).findFirst()
                .ifPresent(p -> state.setCurrentHeartRate((int) p.getHeartRate()));
        RunTrackPoint anchor = recent.stream()
                .filter(p -> p.isAccepted() && p.getLatitude() != null && p.getSegmentIndex() == segment)
                .findFirst().orElse(null);
        if (anchor != null) {
            state.setLastLat(anchor.getLatitude());
            state.setLastLng(anchor.getLongitude());
            state.setLastAcceptedAt(TimeUtils.toEpochMilli(anchor.getRecordedAt()));
            state.setLastAcceptedSegment(segment);
            long since = TimeUtils.toEpochMilli(anchor.getRecordedAt().minus(properties.getPaceWindow()));
            List<WindowPoint> window = new ArrayList<>();
            for (int i = recent.size() - 1; i >= 0 && window.size() < REBUILD_POINTS; i--) {
                RunTrackPoint p = recent.get(i);
                if (p.isAccepted() && p.getSegmentIndex() == segment && TimeUtils.toEpochMilli(p.getRecordedAt()) >= since) {
                    window.add(new WindowPoint(TimeUtils.toEpochMilli(p.getRecordedAt()), p.getCumulativeM()));
                }
            }
            state.setWindow(window);
        }
        return state;
    }

    // Giữ các điểm trong pace-window tính tới điểm cuối, tối đa 60 điểm
    List<WindowPoint> trimWindow(List<WindowPoint> window) {
        if (window == null || window.isEmpty()) {
            return List.of();
        }
        long last = window.get(window.size() - 1).getRecordedAt();
        long windowMs = properties.getPaceWindow().toMillis();
        List<WindowPoint> kept = window.stream().filter(p -> last - p.getRecordedAt() <= windowMs).toList();
        return kept.size() > MAX_WINDOW_POINTS ? kept.subList(kept.size() - MAX_WINDOW_POINTS, kept.size()) : kept;
    }

    private static LiveRunState fromRedis(String runId, Map<Object, Object> hash, List<String> window) {
        List<WindowPoint> points = new ArrayList<>();
        for (String item : window) {
            int sep = item.indexOf(':');
            if (sep > 0) {
                points.add(new WindowPoint(Long.parseLong(item.substring(0, sep)),
                        Double.parseDouble(item.substring(sep + 1))));
            }
        }
        return LiveRunState.builder()
                .runId(runId)
                .lastLat(toDouble(hash.get(LAST_LAT)))
                .lastLng(toDouble(hash.get(LAST_LNG)))
                .lastAcceptedAt(toLong(hash.get(LAST_ACCEPTED_AT)))
                .lastAcceptedSegment(toInteger(hash.get(LAST_ACCEPTED_SEGMENT)))
                .segmentIndex(toInteger(hash.get(SEGMENT_INDEX)) == null ? 0 : toInteger(hash.get(SEGMENT_INDEX)))
                .currentHeartRate(toInteger(hash.get(CURRENT_HEART_RATE)))
                .deviceConnected(!"false".equals(hash.get(DEVICE_CONNECTED)))
                .kfAt(toLong(hash.get(KF_AT)))
                .kfLat(toDouble(hash.get(KF_LAT)))
                .kfLng(toDouble(hash.get(KF_LNG)))
                .kfHeading(toDouble(hash.get(KF_HEADING)))
                .kfHeartRate(toInteger(hash.get(KF_HEART_RATE)))
                .kfPausedSegment(toInteger(hash.get(KF_PAUSED_SEGMENT)))
                .window(points)
                .build();
    }

    private static void put(Map<String, String> hash, String field, Object value) {
        if (value != null) {
            hash.put(field, value.toString());
        }
    }

    private void deleteQuietly(String key) {
        try {
            redis.delete(key);
        } catch (Exception ignored) {
            // Redis đang lỗi: key sẽ hết TTL
        }
    }

    private static Double toDouble(Object v) {
        return v == null ? null : Double.valueOf(v.toString());
    }

    private static Long toLong(Object v) {
        return v == null ? null : Long.valueOf(v.toString());
    }

    private static Integer toInteger(Object v) {
        return v == null ? null : Integer.valueOf(v.toString());
    }
}
