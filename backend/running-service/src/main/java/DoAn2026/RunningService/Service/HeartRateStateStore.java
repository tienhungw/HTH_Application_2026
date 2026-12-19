package DoAn2026.RunningService.Service;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import DoAn2026.RunningService.Dto.Realtime.LiveRunUpdate;
import DoAn2026.RunningService.Entity.RunHeartRateAlert;
import DoAn2026.RunningService.Enums.AlertOutcome;
import DoAn2026.RunningService.Enums.AlertPhase;
import DoAn2026.RunningService.Enums.SosSource;
import DoAn2026.RunningService.Job.HeartRateDeadlineJob;
import DoAn2026.RunningService.Repository.HeartRateAlertRepository;
import DoAn2026.RunningService.Repository.SosRecordRepository;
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
import java.util.Set;

/**
 * Trạng thái cảnh báo nhịp tim trong Redis và danh sách hạn của các cảnh báo đang mở (sorted set).
 * Thiếu key (lần đầu, Redis khởi động lại) thì dựng lại từ run_heart_rate_alerts và sos_requests: không mất
 * bộ đếm lần bỏ lỡ, không gửi SOS hai lần.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HeartRateStateStore {

    static final String PHASE = "phase";
    static final String OVER_SINCE = "overSince";
    static final String LAST_SAMPLE_AT = "lastSampleAt";
    static final String ALERT_ID = "alertId";
    static final String DEADLINE = "deadline";
    static final String UNTIL = "until";
    static final String MISSES = "misses";
    private static final List<String> NULLABLE = List.of(OVER_SINCE, LAST_SAMPLE_AT, ALERT_ID, DEADLINE, UNTIL);

    private final StringRedisTemplate redis;
    private final RunningProperties properties;
    private final HeartRateAlertRepository alertRepository;
    private final SosRecordRepository sosRepository;

    // Gọi trong transaction có khóa dòng buổi chạy (dựng lại cần đọc database)
    public HeartRateState load(String runId) {
        HeartRateState state = peek(runId);
        return state != null ? state : rebuild(runId);
    }

    // Chỉ đọc Redis, không dựng lại (hiển thị trong LiveRunUpdate); null khi chưa có
    public HeartRateState peek(String runId) {
        try {
            Map<Object, Object> hash = redis.opsForHash().entries(RedisKeys.runningHeartRate(runId));
            return hash.isEmpty() ? null : fromHash(runId, hash);
        } catch (Exception e) {
            log.warn("Redis unavailable while loading heart-rate state of run {}: {}", runId, e.getMessage());
            return null;
        }
    }

    /**
     * Ghi khi còn giữ khóa dòng buổi chạy (trong transaction): mọi thay đổi trạng thái của RunSafetyServiceImpl đi qua
     * đây. Transaction không commit thì xóa key, lần sau dựng lại từ database. Xem {@link LockedRedisWrite}.
     */
    public void saveInTransaction(HeartRateState state) {
        LockedRedisWrite.write(() -> save(state), () -> delete(RedisKeys.runningHeartRate(state.getRunId())));
    }

    /**
     * Xóa trường null, ghi các trường còn lại, đặt TTL: một khối MULTI/EXEC, luồng khác không đọc được trạng thái nửa
     * chừng (ví dụ đã xóa alertId nhưng phase chưa đổi).
     */
    public void save(HeartRateState state) {
        String key = RedisKeys.runningHeartRate(state.getRunId());
        try {
            Map<String, String> hash = new HashMap<>();
            hash.put(PHASE, state.getPhase().name());
            hash.put(MISSES, Integer.toString(state.getMisses()));
            put(hash, OVER_SINCE, state.getOverSince());
            put(hash, LAST_SAMPLE_AT, state.getLastSampleAt());
            put(hash, ALERT_ID, state.getAlertId());
            put(hash, DEADLINE, state.getDeadline());
            put(hash, UNTIL, state.getUntil());
            List<Object> absent = new ArrayList<>();
            for (String field : NULLABLE) {
                if (!hash.containsKey(field)) {
                    absent.add(field);
                }
            }
            redis.execute(new SessionCallback<List<Object>>() {
                @Override
                @SuppressWarnings("unchecked")
                public <K, V> List<Object> execute(RedisOperations<K, V> operations) {
                    RedisOperations<String, String> ops = (RedisOperations<String, String>) operations;
                    ops.multi();
                    if (!absent.isEmpty()) {
                        ops.opsForHash().delete(key, absent.toArray());
                    }
                    ops.opsForHash().putAll(key, hash);
                    ops.expire(key, properties.getLiveTtl());
                    return ops.exec();
                }
            });
        } catch (Exception e) {
            // Lần sau dựng lại từ database
            log.warn("Failed to save heart-rate state of run {}: {}", state.getRunId(), e.getMessage());
            delete(key);
        }
    }

    private void delete(String key) {
        try {
            redis.delete(key);
        } catch (Exception ignored) {
            // Redis đang lỗi: key hết TTL
        }
    }

    public void addDeadline(String runId, long deadlineMillis) {
        try {
            redis.opsForZSet().add(RedisKeys.runningAlertDeadlines(), runId, deadlineMillis);
        } catch (Exception e) {
            // Job còn quét database dự phòng (HeartRateDeadlineJob.sweepDatabase)
            log.warn("Failed to schedule heart-rate deadline of run {}: {}", runId, e.getMessage());
        }
    }

    /**
     * @return true nếu chính lần gọi này xóa được (ZREM trả 1): chỉ bên đó được xử lý hạn
     */
    public boolean removeDeadline(String runId) {
        try {
            Long removed = redis.opsForZSet().remove(RedisKeys.runningAlertDeadlines(), runId);
            return removed != null && removed > 0;
        } catch (Exception e) {
            log.warn("Failed to remove heart-rate deadline of run {}: {}", runId, e.getMessage());
            return false;
        }
    }

    public Set<String> dueDeadlines(long maxScore) {
        try {
            Set<String> due = redis.opsForZSet().rangeByScore(RedisKeys.runningAlertDeadlines(), 0, maxScore);
            return due == null ? Set.of() : due;
        } catch (Exception e) {
            log.warn("Redis unavailable while sweeping heart-rate deadlines: {}", e.getMessage());
            return Set.of();
        }
    }

    public void clear(String runId) {
        try {
            redis.opsForZSet().remove(RedisKeys.runningAlertDeadlines(), runId);
            redis.delete(RedisKeys.runningHeartRate(runId));
        } catch (Exception e) {
            log.warn("Failed to clear heart-rate state of run {}: {}", runId, e.getMessage());
        }
    }

    /**
     * Đã gửi SOS tự động → SOS_SENT. Cảnh báo mới nhất còn mở → ALERTING. Còn lại: số lần bỏ lỡ liên tục là số
     * cảnh báo MISSED mới nhất liền nhau; cảnh báo cuối MISSED → COOLDOWN, ACKNOWLEDGED → MUTED (tính từ lúc đóng).
     * Gọi trong transaction có khóa dòng buổi chạy; RunSafetyServiceImpl cũng gọi khi trạng thái Redis mâu thuẫn database.
     */
    public HeartRateState rebuild(String runId) {
        HeartRateState state = HeartRateState.builder().runId(runId).build();
        if (sosRepository.existsByRunIdAndSource(runId, SosSource.AUTO_HEART_RATE)) {
            state.setPhase(AlertPhase.SOS_SENT);
            return state;
        }
        List<RunHeartRateAlert> recent = alertRepository.findTop20ByRunIdOrderByStartedAtDesc(runId);
        if (recent.isEmpty()) {
            return state;
        }
        RunHeartRateAlert latest = recent.get(0);
        int index = latest.getOutcome() == null ? 1 : 0;
        int misses = 0;
        while (index < recent.size() && recent.get(index).getOutcome() == AlertOutcome.MISSED) {
            misses++;
            index++;
        }
        state.setMisses(misses);
        if (latest.getOutcome() == null) {
            state.setPhase(AlertPhase.ALERTING);
            state.setAlertId(latest.getId());
            state.setDeadline(TimeUtils.toEpochMilli(latest.getDeadlineAt()));
            addDeadline(runId, state.getDeadline());
        } else if (latest.getOutcome() == AlertOutcome.MISSED) {
            state.setPhase(AlertPhase.COOLDOWN);
            state.setUntil(TimeUtils.toEpochMilli(latest.getEndedAt().plus(properties.getHeartRate().getCooldownAfterMiss())));
        } else if (latest.getOutcome() == AlertOutcome.ACKNOWLEDGED) {
            state.setPhase(AlertPhase.MUTED);
            state.setUntil(TimeUtils.toEpochMilli(latest.getEndedAt().plus(properties.getHeartRate().getMuteAfterAck())));
        }
        log.info("Rebuilt heart-rate state of run {}: {} misses={}", runId, state.getPhase(), misses);
        return state;
    }

    private static HeartRateState fromHash(String runId, Map<Object, Object> hash) {
        Object phase = hash.get(PHASE);
        return HeartRateState.builder()
                .runId(runId)
                .phase(phase == null ? AlertPhase.MONITORING : AlertPhase.valueOf(phase.toString()))
                .overSince(toLong(hash.get(OVER_SINCE)))
                .lastSampleAt(toLong(hash.get(LAST_SAMPLE_AT)))
                .alertId(hash.get(ALERT_ID) == null ? null : Ids.normalize(hash.get(ALERT_ID).toString()))
                .deadline(toLong(hash.get(DEADLINE)))
                .until(toLong(hash.get(UNTIL)))
                .misses(hash.get(MISSES) == null ? 0 : Integer.parseInt(hash.get(MISSES).toString()))
                .build();
    }

    private static void put(Map<String, String> hash, String field, Object value) {
        if (value != null) {
            hash.put(field, value.toString());
        }
    }

    private static Long toLong(Object v) {
        return v == null ? null : Long.valueOf(v.toString());
    }
}
