package DoAn2026.DeviceService.Service;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Event.Payload.DevicePayloads.TelemetryReceivedPayload;
import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.DeviceProperties;
import DoAn2026.DeviceService.Dto.Response.LatestTelemetryResponse;
import DoAn2026.DeviceService.Enums.DeviceHistoryReason;
import DoAn2026.DeviceService.Event.DeviceEventPublisher;
import DoAn2026.DeviceService.Mqtt.MqttStatusMessage;
import DoAn2026.DeviceService.Mqtt.MqttTelemetryMessage;
import DoAn2026.DeviceService.Repository.DeviceRepository;
import DoAn2026.DeviceService.Service.DeviceBindingCache.DeviceBinding;
import DoAn2026.DeviceService.Utils.DeviceCodeUtils.TopicRef;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/**
 * Xử lý bản tin MQTT, chạy trên worker của StripedExecutor (không phải thread callback của Paho).
 * Dữ liệu cảm biến không lưu PostgreSQL: chỉ giữ bản tin gần nhất trong Redis và đẩy sang Kafka cho Running Service.
 */
@Slf4j
@Service
public class TelemetryIngestService {

    static final int MAX_PAYLOAD_BYTES = 1024;
    static final double MIN_HEART_RATE = 30;
    static final double MAX_HEART_RATE = 250;
    private static final int MAX_FIRMWARE_LENGTH = 30;

    private final DeviceBindingCache bindingCache;
    private final ConnectionStateService connectionState;
    private final DeviceEventPublisher eventPublisher;
    private final DeviceRepository deviceRepository;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final ObjectMapper lenientReader;
    private final DeviceProperties properties;
    private final Clock clock;
    private final LocationIntegrityService locationIntegrity;

    public TelemetryIngestService(DeviceBindingCache bindingCache,
                                  ConnectionStateService connectionState,
                                  DeviceEventPublisher eventPublisher,
                                  DeviceRepository deviceRepository,
                                  StringRedisTemplate redis,
                                  ObjectMapper objectMapper,
                                  DeviceProperties properties,
                                  Clock clock,
                                  LocationIntegrityService locationIntegrity) {
        this.bindingCache = bindingCache;
        this.connectionState = connectionState;
        this.eventPublisher = eventPublisher;
        this.deviceRepository = deviceRepository;
        this.redis = redis;
        this.objectMapper = objectMapper;
        // Firmware có thể thêm trường mới: không được làm hỏng cả bản tin
        this.lenientReader = objectMapper.copy().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        this.properties = properties;
        this.clock = clock;
        this.locationIntegrity = locationIntegrity;
    }

    // Không bao giờ ném lỗi ra ngoài: một bản tin hỏng không được làm chết worker
    public void handle(TopicRef topic, byte[] payload) {
        try {
            process(topic, payload);
        } catch (Exception e) {
            log.warn("Failed to process MQTT message from {}: {}", topic.getDeviceCode(), e.getMessage());
        }
    }

    public LatestTelemetryResponse findLatest(String deviceId) {
        try {
            String json = redis.opsForValue().get(RedisKeys.deviceLatestTelemetry(deviceId));
            return json == null ? null : objectMapper.readValue(json, LatestTelemetryResponse.class);
        } catch (Exception e) {
            log.warn("Cannot read latest telemetry of {}: {}", deviceId, e.getMessage());
            return null;
        }
    }

    private void process(TopicRef topic, byte[] payload) {
        if (payload == null || payload.length == 0 || payload.length > MAX_PAYLOAD_BYTES) {
            log.debug("Dropping MQTT message from {} with invalid size", topic.getDeviceCode());
            return;
        }
        DeviceBinding binding = bindingCache.find(topic.getDeviceCode());
        if (binding == null || binding.isDisabled()) {
            log.debug("Dropping MQTT message from unknown or disabled device {}", topic.getDeviceCode());
            return;
        }
        if (topic.isTelemetry()) {
            handleTelemetry(topic.getDeviceCode(), binding, payload);
        } else {
            handleStatus(binding, payload);
        }
    }

    private void handleTelemetry(String deviceCode, DeviceBinding binding, byte[] payload) {
        MqttTelemetryMessage message = read(payload, MqttTelemetryMessage.class, deviceCode);
        if (message == null) {
            return;
        }
        LocalDateTime receivedAt = TimeUtils.now(clock);
        Double heartRate = validHeartRate(message.getHeartRate());
        boolean hasLocation = isValidLocation(message.getLatitude(), message.getLongitude());
        Double latitude = hasLocation ? message.getLatitude() : null;
        Double longitude = hasLocation ? message.getLongitude() : null;
        LocalDateTime recordedAt = resolveRecordedAt(message.getTimestamp(), receivedAt, properties.getMaxClockSkew());

        // Bản tin không có số đo vẫn chứng tỏ thiết bị còn kết nối
        connectionState.touch(binding.getDeviceId(), DeviceHistoryReason.MQTT_CONNECTED);
        if (heartRate == null && !hasLocation) {
            return;
        }
        saveLatest(binding.getDeviceId(), LatestTelemetryResponse.builder()
                .deviceCode(deviceCode)
                .heartRate(heartRate)
                .latitude(latitude)
                .longitude(longitude)
                .recordedAt(recordedAt)
                .receivedAt(receivedAt)
                .build());
        if (hasLocation) {
            // Chỉ gắn cờ: lỗi ở đây không được làm mất bản tin
            try {
                locationIntegrity.onFix(binding, deviceCode, latitude, longitude, recordedAt);
            } catch (Exception e) {
                log.warn("Location integrity check failed for {}: {}", deviceCode, e.getMessage());
            }
        }
        // Bản tin thuộc về người đang dùng thiết bị (phiên sử dụng). Không ai dùng thì không phát: Running Service
        // chỉ xử lý bản tin của buổi chạy đang diễn ra nên trước đây cũng bỏ các bản tin này; /me/latest đọc Redis ở trên
        if (binding.isInUse()) {
            eventPublisher.publishTelemetry(TelemetryReceivedPayload.builder()
                    .userId(binding.getActiveUserId())
                    .deviceId(binding.getDeviceId())
                    .deviceCode(deviceCode)
                    .heartRate(heartRate)
                    .latitude(latitude)
                    .longitude(longitude)
                    .recordedAt(recordedAt)
                    .receivedAt(receivedAt)
                    .build());
        }
    }

    private void handleStatus(DeviceBinding binding, byte[] payload) {
        MqttStatusMessage message = read(payload, MqttStatusMessage.class, binding.getDeviceId().toString());
        if (message == null || message.getStatus() == null) {
            return;
        }
        switch (message.getStatus().trim().toLowerCase(Locale.ROOT)) {
            case MqttStatusMessage.ONLINE -> {
                connectionState.touch(binding.getDeviceId(), DeviceHistoryReason.MQTT_CONNECTED);
                String firmware = message.getFirmware() == null ? null : message.getFirmware().trim();
                if (firmware != null && !firmware.isEmpty() && firmware.length() <= MAX_FIRMWARE_LENGTH) {
                    deviceRepository.updateFirmwareVersion(binding.getDeviceId(), firmware);
                }
            }
            case MqttStatusMessage.HEARTBEAT -> connectionState.touch(binding.getDeviceId(), DeviceHistoryReason.MQTT_CONNECTED);
            // Last Will do broker phát khi thiết bị rớt đột ngột, hoặc firmware gửi khi tắt chủ động
            case MqttStatusMessage.OFFLINE -> connectionState.markOffline(binding.getDeviceId(), DeviceHistoryReason.LAST_WILL);
            default -> log.debug("Unknown status '{}' from device {}", message.getStatus(), binding.getDeviceId());
        }
    }

    private void saveLatest(String deviceId, LatestTelemetryResponse latest) {
        try {
            redis.opsForValue().set(RedisKeys.deviceLatestTelemetry(deviceId), objectMapper.writeValueAsString(latest),
                    properties.getLatestTelemetryTtl());
        } catch (Exception e) {
            log.warn("Cannot store latest telemetry of {}: {}", deviceId, e.getMessage());
        }
    }

    private <T> T read(byte[] payload, Class<T> type, String source) {
        try {
            return lenientReader.readValue(payload, type);
        } catch (Exception e) {
            log.debug("Invalid JSON from {}: {}", source, e.getMessage());
            return null;
        }
    }

    // Ngoài khoảng sinh lý (cảm biến trượt, nhiễu) thì coi như chưa đo, không bỏ cả bản tin
    static Double validHeartRate(Double value) {
        if (value == null || value.isNaN() || value < MIN_HEART_RATE || value > MAX_HEART_RATE) {
            return null;
        }
        return value;
    }

    // (0, 0) là giá trị mặc định khi GPS chưa bắt được vệ tinh, không phải vị trí thật
    static boolean isValidLocation(Double latitude, Double longitude) {
        if (latitude == null || longitude == null || latitude.isNaN() || longitude.isNaN()) {
            return false;
        }
        if (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) {
            return false;
        }
        return !(latitude == 0 && longitude == 0);
    }

    // Giờ thiết bị sai (chưa đồng bộ NTP) mà vẫn dùng thì điểm đo bị xếp sai vị trí trong buổi chạy
    static LocalDateTime resolveRecordedAt(String timestamp, LocalDateTime receivedAt, Duration maxClockSkew) {
        if (timestamp == null || timestamp.isBlank()) {
            return receivedAt;
        }
        try {
            LocalDateTime recorded = TimeUtils.parse(timestamp.trim());
            Duration skew = Duration.between(recorded, receivedAt).abs();
            return skew.compareTo(maxClockSkew) > 0 ? receivedAt : recorded;
        } catch (DateTimeParseException e) {
            return receivedAt;
        }
    }
}
