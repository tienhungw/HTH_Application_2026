package DoAn2026.RunningService.Service;

import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Bộ đệm đủ điểm của buổi đang chạy: Redis list running:points:{runId}, mỗi phần tử một {@link TrackSample}. Database chỉ
 * lưu điểm mốc; lúc kết thúc RunSessionServiceImpl đọc bộ đệm này (đủ khi số phần tử = runs.points_received).
 *
 * <p>Ghi SAU COMMIT bằng RPUSH, khác với trạng thái ở Prompt 9 (LockedRedisWrite): danh sách chỉ nối thêm, không đọc–sửa–
 * ghi nên không có chuyện ghi đè trạng thái cũ; điểm của một buổi chạy được xử lý tuần tự (Kafka key = userId, khóa dòng
 * runs) nên thứ tự giữ đúng. Transaction rollback thì điểm không được nối (đúng như database). Điểm đang chờ commit vẫn
 * đọc được trong cùng transaction ({@link #read}): điểm làm buổi chạy tự tới đích được tính ngay trong transaction đó.
 * Redis lỗi khi ghi: bộ đệm thiếu, lúc kết thúc tự dùng điểm mốc (track_source = KEYFRAMES).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TrackBuffer {

    private static final Object PENDING_KEY = new Object();

    private final StringRedisTemplate redis;
    private final RunningProperties properties;

    public void append(String runId, TrackSample sample) {
        String encoded = sample.encode();
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            push(runId, List.of(encoded));
            return;
        }
        pending().computeIfAbsent(runId, id -> new ArrayList<>()).add(encoded);
    }

    /**
     * Mọi điểm theo thứ tự nhận (kể cả điểm đang chờ commit trong transaction hiện tại); null khi Redis lỗi.
     */
    public List<TrackSample> read(String runId) {
        List<String> stored;
        try {
            stored = redis.opsForList().range(RedisKeys.runningPoints(runId), 0, -1);
        } catch (Exception e) {
            log.warn("Redis unavailable while reading track buffer of run {}: {}", runId, e.getMessage());
            return null;
        }
        List<String> all = new ArrayList<>(stored == null ? List.of() : stored);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            @SuppressWarnings("unchecked")
            Map<String, List<String>> pending = (Map<String, List<String>>) TransactionSynchronizationManager.getResource(PENDING_KEY);
            if (pending != null && pending.containsKey(runId)) {
                all.addAll(pending.get(runId));
            }
        }
        List<TrackSample> samples = new ArrayList<>(all.size());
        try {
            for (String value : all) {
                samples.add(TrackSample.decode(value));
            }
        } catch (IllegalArgumentException e) {
            log.warn("Corrupt track buffer of run {}: {}", runId, e.getMessage());
            return null;
        }
        return samples;
    }

    public void clear(String runId) {
        try {
            redis.delete(RedisKeys.runningPoints(runId));
        } catch (Exception e) {
            log.warn("Failed to clear track buffer of run {}: {}", runId, e.getMessage());
        }
    }

    // Điểm chờ commit của transaction hiện tại, theo buổi chạy; một callback sau commit RPUSH tất cả
    @SuppressWarnings("unchecked")
    private Map<String, List<String>> pending() {
        Map<String, List<String>> pending = (Map<String, List<String>>) TransactionSynchronizationManager.getResource(PENDING_KEY);
        if (pending == null) {
            Map<String, List<String>> created = new HashMap<>();
            TransactionSynchronizationManager.bindResource(PENDING_KEY, created);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    created.forEach(TrackBuffer.this::push);
                }

                @Override
                public void afterCompletion(int status) {
                    TransactionSynchronizationManager.unbindResourceIfPossible(PENDING_KEY);
                }
            });
            pending = created;
        }
        return pending;
    }

    private void push(String runId, List<String> values) {
        String key = RedisKeys.runningPoints(runId);
        try {
            redis.opsForList().rightPushAll(key, values);
            redis.expire(key, properties.getLiveTtl());
        } catch (Exception e) {
            // Bộ đệm thiếu điểm: lúc kết thúc dùng điểm mốc trong database
            log.warn("Failed to append {} point(s) to track buffer of run {}: {}", values.size(), runId, e.getMessage());
        }
    }
}
