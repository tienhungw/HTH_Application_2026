package DoAn2026.DeviceService.Service;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Enums.DeviceConnectionStatus;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.DeviceService.Entity.Device;
import DoAn2026.DeviceService.Entity.DeviceHistory;
import DoAn2026.DeviceService.Enums.DeviceHistoryEventType;
import DoAn2026.DeviceService.Enums.DeviceHistoryReason;
import DoAn2026.DeviceService.Event.DeviceEventPublisher;
import DoAn2026.DeviceService.Repository.DeviceHistoryRepository;
import DoAn2026.DeviceService.Repository.DeviceRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Trạng thái ONLINE/OFFLINE. Sorted set device:online (member = deviceId, score = epoch millis lần cuối
 * nhận tin) là nguồn sự thật cho "đang online"; database chỉ lưu lần chuyển trạng thái.
 * Thiết bị OFFLINE khi: nhận Last Will (rớt đột ngột), hoặc quá offline-timeout không có bản tin nào
 * (Last Will không tới vì broker khởi động lại, mạng chập chờn).
 */
@Slf4j
@Service
public class ConnectionStateService {

    private static final String ONLINE_SET = RedisKeys.deviceOnlineSet();

    private final StringRedisTemplate redis;
    private final DeviceRepository deviceRepository;
    private final DeviceHistoryRepository historyRepository;
    private final DeviceEventPublisher eventPublisher;
    private final Clock clock;
    private final TransactionTemplate newTransaction;

    public ConnectionStateService(StringRedisTemplate redis,
                                  DeviceRepository deviceRepository,
                                  DeviceHistoryRepository historyRepository,
                                  DeviceEventPublisher eventPublisher,
                                  Clock clock,
                                  PlatformTransactionManager transactionManager) {
        this.redis = redis;
        this.deviceRepository = deviceRepository;
        this.historyRepository = historyRepository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
        // Luôn transaction riêng: được gọi cả từ luồng MQTT lẫn giữa thao tác admin, kết quả không phụ thuộc người gọi
        this.newTransaction = new TransactionTemplate(transactionManager);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * Đánh dấu thiết bị còn sống. ZADD nguyên tử: trả 1 khi member mới được thêm, nghĩa là thiết bị vừa
     * chuyển OFFLINE -> ONLINE. Hai bản tin đến gần nhau không sinh hai bản ghi lịch sử.
     */
    public void touch(String deviceId, DeviceHistoryReason reason) {
        long now = clock.millis();
        Boolean added = redis.opsForZSet().add(ONLINE_SET, deviceId.toString(), now);
        if (Boolean.TRUE.equals(added)) {
            transition(deviceId, DeviceConnectionStatus.ONLINE, reason, TimeUtils.fromEpochMilli(now));
        }
    }

    /**
     * Chỉ luồng ZREM được 1 mới chuyển OFFLINE (job quét và Last Will có thể chạy cùng lúc).
     */
    public void markOffline(String deviceId, DeviceHistoryReason reason) {
        String member = deviceId.toString();
        Double score = redis.opsForZSet().score(ONLINE_SET, member);
        Long removed = redis.opsForZSet().remove(ONLINE_SET, member);
        if (removed == null || removed == 0) {
            return;
        }
        LocalDateTime lastSeen = score == null ? TimeUtils.now(clock) : TimeUtils.fromEpochMilli(score.longValue());
        transition(deviceId, DeviceConnectionStatus.OFFLINE, reason, lastSeen);
    }

    /**
     * Admin vô hiệu thiết bị: chuyển OFFLINE kể cả khi Redis không còn dấu vết nhưng database vẫn ghi ONLINE.
     */
    public void forceOffline(Device device, DeviceHistoryReason reason) {
        String member = device.getId().toString();
        Double score = redis.opsForZSet().score(ONLINE_SET, member);
        redis.opsForZSet().remove(ONLINE_SET, member);
        LocalDateTime lastSeen = score == null ? device.getLastSeenAt() : TimeUtils.fromEpochMilli(score.longValue());
        transition(device.getId(), DeviceConnectionStatus.OFFLINE, reason, lastSeen);
    }

    // Job quét: thiết bị quá offlineTimeout không gửi gì
    public int sweepStale(Duration offlineTimeout, int limit) {
        long cutoff = clock.millis() - offlineTimeout.toMillis();
        Set<String> stale = redis.opsForZSet().rangeByScore(ONLINE_SET, 0, cutoff, 0, limit);
        if (stale == null || stale.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (String member : stale) {
            try {
                markOffline(Ids.normalize(member), DeviceHistoryReason.HEARTBEAT_TIMEOUT);
                count++;
            } catch (IllegalArgumentException e) {
                redis.opsForZSet().remove(ONLINE_SET, member);
            } catch (Exception e) {
                log.warn("Failed to mark device {} offline: {}", member, e.getMessage());
            }
        }
        return count;
    }

    /**
     * Lúc khởi động: database ghi ONLINE nhưng Redis không còn dấu vết (Redis bị xóa, service tắt lâu)
     * thì chuyển OFFLINE. Sau đó broker gửi lại bản tin status được giữ lại (retained) nên thiết bị nào
     * thật sự online sẽ tự chuyển lại ONLINE.
     */
    public void reconcileOnStartup() {
        List<Device> online = deviceRepository.findByConnectionStatus(DeviceConnectionStatus.ONLINE);
        int fixed = 0;
        for (Device device : online) {
            if (redis.opsForZSet().score(ONLINE_SET, device.getId().toString()) == null) {
                transition(device.getId(), DeviceConnectionStatus.OFFLINE, DeviceHistoryReason.SERVICE_RESTART,
                        device.getLastSeenAt());
                fixed++;
            }
        }
        log.info("Connection state reconciled: {} device(s) marked OFFLINE after restart", fixed);
    }

    // Thiết bị ONLINE: lần cuối nhận tin nằm trong Redis (database chỉ cập nhật khi đổi trạng thái)
    public LocalDateTime lastSeenOf(Device device) {
        if (device.getConnectionStatus() == DeviceConnectionStatus.ONLINE) {
            Double score = redis.opsForZSet().score(ONLINE_SET, device.getId().toString());
            if (score != null) {
                return TimeUtils.fromEpochMilli(score.longValue());
            }
        }
        return device.getLastSeenAt();
    }

    // Một lệnh ZMSCORE cho cả trang
    public Map<String, LocalDateTime> lastSeenOf(Collection<Device> devices) {
        Map<String, LocalDateTime> result = new HashMap<>();
        if (devices.isEmpty()) {
            return result;
        }
        List<Device> list = List.copyOf(devices);
        List<Double> scores = redis.opsForZSet().score(ONLINE_SET,
                list.stream().map(d -> d.getId().toString()).toArray());
        for (int i = 0; i < list.size(); i++) {
            Device device = list.get(i);
            Double score = scores == null ? null : scores.get(i);
            boolean online = device.getConnectionStatus() == DeviceConnectionStatus.ONLINE;
            result.put(device.getId(), online && score != null
                    ? TimeUtils.fromEpochMilli(score.longValue())
                    : device.getLastSeenAt());
        }
        return result;
    }

    /**
     * UPDATE có điều kiện trả 0 nghĩa là đã ở trạng thái đó: không ghi lịch sử, không phát event.
     * Thiết bị đang có người dùng thì báo cho Running Service (chuyển sang GPS điện thoại khi thiết bị mất kết nối).
     */
    void transition(String deviceId, DeviceConnectionStatus to, DeviceHistoryReason reason, LocalDateTime lastSeen) {
        newTransaction.executeWithoutResult(status -> {
            if (deviceRepository.updateConnectionStatus(deviceId, to, lastSeen) == 0) {
                return;
            }
            Device device = deviceRepository.findById(deviceId).orElse(null);
            if (device == null) {
                return;
            }
            DeviceHistoryEventType eventType = to == DeviceConnectionStatus.ONLINE
                    ? DeviceHistoryEventType.ONLINE
                    : DeviceHistoryEventType.OFFLINE;
            historyRepository.save(DeviceHistory.of(device, device.getActiveUserId(), eventType, reason, null, null));
            // Chỉ người đang dùng thiết bị cần biết (Running Service chuyển sang GPS điện thoại khi mất kết nối)
            if (device.getActiveUserId() != null) {
                eventPublisher.publishStatusChanged(device.getActiveUserId(), device.getId(), device.getDeviceCode(),
                        to, reason, lastSeen);
            }
            log.info("Device {} is now {} ({})", device.getDeviceCode(), to, reason);
        });
    }
}
