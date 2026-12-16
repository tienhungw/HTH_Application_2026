package DoAn2026.DeviceService.Service;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Event.Payload.DevicePayloads.LocationAnomalyPayload;
import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.DeviceProperties;
import DoAn2026.DeviceService.Entity.DeviceHistory;
import DoAn2026.DeviceService.Enums.DeviceHistoryEventType;
import DoAn2026.DeviceService.Enums.DeviceHistoryReason;
import DoAn2026.DeviceService.Event.DeviceEventPublisher;
import DoAn2026.DeviceService.Repository.DeviceHistoryRepository;
import DoAn2026.DeviceService.Repository.DeviceRepository;
import DoAn2026.DeviceService.Service.DeviceBindingCache.DeviceBinding;
import DoAn2026.DeviceService.Utils.TravelCheck.Fix;
import DoAn2026.DeviceService.Utils.TravelCheck.Outcome;
import DoAn2026.DeviceService.Utils.TravelCheck;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * Cảnh báo IMPOSSIBLE_TRAVEL với mọi bản tin có GPS, kể cả ngoài buổi chạy (luật ở TravelCheck).
 * Vị trí hợp lệ gần nhất và ứng viên nằm ở Redis (không đọc database mỗi bản tin); database giữ bản sao, ghi tối đa
 * mỗi last-fix-persist-interval và chỉ đọc khi Redis không có.
 * Xác nhận bất thường thì ghi lịch sử thiết bị (admin xem); thiết bị đang có người dùng thì phát
 * device.location-anomaly để Running gắn cờ buổi chạy. Chỉ gắn cờ, không chặn dữ liệu.
 */
@Slf4j
@Service
public class LocationIntegrityService {

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final DeviceRepository deviceRepository;
    private final DeviceHistoryRepository historyRepository;
    private final DeviceEventPublisher eventPublisher;
    private final DeviceProperties properties;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public LocationIntegrityService(StringRedisTemplate redis, ObjectMapper objectMapper,
                                    DeviceRepository deviceRepository, DeviceHistoryRepository historyRepository,
                                    DeviceEventPublisher eventPublisher, DeviceProperties properties,
                                    PlatformTransactionManager transactionManager, Clock clock) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.deviceRepository = deviceRepository;
        this.historyRepository = historyRepository;
        this.eventPublisher = eventPublisher;
        this.properties = properties;
        this.transaction = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    public Outcome onFix(DeviceBinding binding, String deviceCode, double lat, double lng, LocalDateTime at) {
        String deviceId = binding.getDeviceId();
        DeviceProperties.Integrity rules = properties.getIntegrity();
        Fix current = new Fix(lat, lng, at);
        Fix last = loadLastFix(deviceId);
        Fix candidate = read(RedisKeys.deviceTravelCandidate(deviceId));
        Outcome outcome = TravelCheck.check(last, candidate, current, rules.getImpossibleTravelMinDistanceM(),
                rules.getImpossibleTravelMaxSpeedKmh(), rules.getImpossibleTravelConfirmRadiusM());
        switch (outcome.getAction()) {
            case ACCEPT -> {
                saveLastFix(deviceId, current, false);
                if (candidate != null) {
                    // Điểm nhảy trước đó chỉ là một điểm GPS lỗi: bỏ
                    redis.delete(RedisKeys.deviceTravelCandidate(deviceId));
                }
            }
            case PENDING -> write(RedisKeys.deviceTravelCandidate(deviceId), current, rules.getTravelCandidateTtl());
            case CONFIRMED -> {
                redis.delete(RedisKeys.deviceTravelCandidate(deviceId));
                saveLastFix(deviceId, current, true);
                report(binding, deviceCode, last, outcome);
            }
        }
        return outcome;
    }

    private void report(DeviceBinding binding, String deviceCode, Fix from, Outcome outcome) {
        Fix to = outcome.getConfirmedFix();
        String note = String.format(Locale.ROOT, "%.1f km, ~%.0f km/h: (%.5f, %.5f) %s -> (%.5f, %.5f) %s",
                outcome.getDistanceMeters() / 1000, outcome.getSpeedKmh(), from.getLat(), from.getLng(), from.getAt(),
                to.getLat(), to.getLng(), to.getAt());
        log.warn("IMPOSSIBLE_TRAVEL on device {}: {}", deviceCode, note);
        String deviceId = binding.getDeviceId();
        String userId = binding.getActiveUserId();
        transaction.executeWithoutResult(status -> historyRepository.save(DeviceHistory.of(
                deviceRepository.getReferenceById(deviceId), userId, DeviceHistoryEventType.LOCATION_ANOMALY,
                DeviceHistoryReason.IMPOSSIBLE_TRAVEL, note, null)));
        if (binding.isInUse()) {
            eventPublisher.publishLocationAnomaly(LocationAnomalyPayload.builder()
                    .deviceId(deviceId)
                    .deviceCode(deviceCode)
                    .userId(userId)
                    .runId(binding.getActiveRunId())
                    .fromLatitude(from.getLat())
                    .fromLongitude(from.getLng())
                    .fromAt(from.getAt())
                    .toLatitude(to.getLat())
                    .toLongitude(to.getLng())
                    .toAt(to.getAt())
                    .distanceMeters(outcome.getDistanceMeters())
                    .speedKmh(outcome.getSpeedKmh())
                    .detectedAt(TimeUtils.now(clock))
                    .build());
        }
    }

    private Fix loadLastFix(String deviceId) {
        Fix cached = read(RedisKeys.deviceLastFix(deviceId));
        if (cached != null) {
            return cached;
        }
        return deviceRepository.findLastFix(deviceId)
                .filter(f -> f.getLat() != null && f.getLng() != null && f.getAt() != null)
                .map(f -> new Fix(f.getLat(), f.getLng(), f.getAt()))
                .orElse(null);
    }

    private void saveLastFix(String deviceId, Fix fix, boolean persistNow) {
        DeviceProperties.Integrity rules = properties.getIntegrity();
        write(RedisKeys.deviceLastFix(deviceId), fix, rules.getLastFixTtl());
        // Ghi database thưa (SET NX có TTL), trừ khi vừa xác nhận bất thường
        Boolean due = persistNow ? Boolean.TRUE : redis.opsForValue()
                .setIfAbsent(RedisKeys.deviceLastFixPersisted(deviceId), "1", rules.getLastFixPersistInterval());
        if (Boolean.TRUE.equals(due)) {
            deviceRepository.updateLastFix(deviceId, fix.getLat(), fix.getLng(), fix.getAt());
        }
    }

    private Fix read(String key) {
        try {
            String json = redis.opsForValue().get(key);
            return json == null ? null : objectMapper.readValue(json, Fix.class);
        } catch (Exception e) {
            log.debug("Cannot read {}: {}", key, e.getMessage());
            return null;
        }
    }

    private void write(String key, Fix fix, java.time.Duration ttl) {
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(fix), ttl);
        } catch (Exception e) {
            log.debug("Cannot write {}: {}", key, e.getMessage());
        }
    }
}
