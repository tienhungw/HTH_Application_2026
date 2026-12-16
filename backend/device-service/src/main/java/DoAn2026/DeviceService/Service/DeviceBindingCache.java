package DoAn2026.DeviceService.Service;

import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Utils.TransactionUtils;
import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.DeviceProperties;
import DoAn2026.DeviceService.Entity.Device;
import DoAn2026.DeviceService.Enums.DeviceLifecycleStatus;
import DoAn2026.DeviceService.Repository.DeviceRepository;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;


/**
 * Bộ nhớ đệm deviceCode -> deviceId, chủ, trạng thái trong Redis. Mỗi thiết bị gửi 1 bản tin / 2 giây,
 * không thể truy vấn PostgreSQL cho từng bản tin. Ghi đè ngay sau mỗi lần ghép, gỡ, vô hiệu, bật lại
 * để dữ liệu không bị phát nhầm sang người dùng cũ.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeviceBindingCache {

    private final StringRedisTemplate redis;
    private final DeviceRepository deviceRepository;
    private final ObjectMapper objectMapper;
    private final DeviceProperties properties;

    /**
     * @return null nếu thiết bị không tồn tại
     */
    public DeviceBinding find(String deviceCode) {
        String key = RedisKeys.deviceBinding(deviceCode);
        try {
            String json = redis.opsForValue().get(key);
            if (json != null) {
                return objectMapper.readValue(json, DeviceBinding.class);
            }
        } catch (Exception e) {
            // Redis lỗi hoặc dữ liệu hỏng: đọc database thay vì bỏ bản tin
            log.warn("Cannot read device binding cache for {}: {}", deviceCode, e.getMessage());
        }
        return deviceRepository.findByDeviceCode(deviceCode)
                .map(device -> {
                    DeviceBinding binding = DeviceBinding.of(device);
                    write(deviceCode, binding);
                    return binding;
                })
                .orElse(null);
    }

    // Ghi sau commit: nếu transaction rollback thì cache vẫn giữ trạng thái cũ, đúng với database
    public void refreshAfterCommit(Device device) {
        String deviceCode = device.getDeviceCode();
        DeviceBinding binding = DeviceBinding.of(device);
        TransactionUtils.runAfterCommit(() -> write(deviceCode, binding));
    }

    private void write(String deviceCode, DeviceBinding binding) {
        try {
            redis.opsForValue().set(RedisKeys.deviceBinding(deviceCode), objectMapper.writeValueAsString(binding),
                    properties.getBindingCacheTtl());
        } catch (Exception e) {
            // Không ghi được thì xóa để lần sau đọc lại database, tránh giữ giá trị cũ
            log.warn("Cannot write device binding cache for {}: {}", deviceCode, e.getMessage());
            try {
                redis.delete(RedisKeys.deviceBinding(deviceCode));
            } catch (Exception ignored) {
                // Redis đang lỗi: key cũ sẽ hết hạn theo TTL
            }
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class DeviceBinding {
        private String deviceId;
        private DeviceLifecycleStatus lifecycleStatus;
        // Người đang dùng thiết bị (phiên sử dụng) và buổi chạy; null nếu không ai dùng
        private String activeUserId;
        private String activeRunId;

        public static DeviceBinding of(Device device) {
            return new DeviceBinding(device.getId(), device.getLifecycleStatus(), device.getActiveUserId(),
                    device.getActiveRunId());
        }

        @JsonIgnore
        public boolean isPaired() {
            return lifecycleStatus == DeviceLifecycleStatus.PAIRED;
        }

        @JsonIgnore
        public boolean isDisabled() {
            return lifecycleStatus == DeviceLifecycleStatus.DISABLED;
        }

        @JsonIgnore
        public boolean isInUse() {
            return activeUserId != null;
        }
    }
}
