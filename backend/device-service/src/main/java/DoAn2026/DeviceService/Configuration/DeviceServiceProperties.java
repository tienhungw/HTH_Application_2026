package DoAn2026.DeviceService.Configuration;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Các nhóm cấu hình của Device trong application.yaml (app.mqtt, app.device, app.user-service).
 * Đăng ký bean ở DeviceConfig.
 */
public final class DeviceServiceProperties {
    private DeviceServiceProperties() {}

    @Getter
    @Setter
    @NoArgsConstructor
    @Validated
    @ConfigurationProperties(prefix = "app.mqtt")
    public static class MqttProperties {

        @NotBlank
        private String brokerUrl;

        // Tài khoản admin của broker (Dynamic Security). Thiếu thì service vẫn chạy nhưng không tạo được thiết bị
        private String adminUsername;
        private String adminPassword;

        // Tài khoản device-service dùng để nhận dữ liệu của mọi thiết bị
        @NotBlank
        private String ingestUsername;
        private String ingestPassword;

        // Địa chỉ trả cho admin để cấu hình thiết bị: demo LAN là IP LAN của máy chạy broker (cổng 1883, không TLS),
        // triển khai thật là mqtt.<tên-miền> (cổng 8883, TLS). Kết nối nội bộ của service vẫn dùng brokerUrl
        @NotBlank
        private String publicHost;
        @Min(1)
        @Max(65535)
        private int publicPort = 1883;
        // Thiết bị phải bật TLS khi kết nối publicHost:publicPort (listener 8883 dùng chứng chỉ Let's Encrypt)
        private boolean publicTls = false;

        @NotNull
        private Duration commandTimeout = Duration.ofSeconds(5);

        @Min(1)
        private int ingestWorkers = 4;

        @Min(1)
        private int ingestQueueCapacity = 2000;

        public boolean isAdminConfigured() {
            return StringUtils.hasText(adminUsername) && StringUtils.hasText(adminPassword);
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @Validated
    @ConfigurationProperties(prefix = "app.device")
    public static class DeviceProperties {

        // Quá thời gian này không nhận bản tin nào thì coi là mất kết nối
        @NotNull
        private Duration offlineTimeout = Duration.ofSeconds(15);

        @NotNull
        private Duration offlineSweepInterval = Duration.ofSeconds(5);

        @NotNull
        private Duration latestTelemetryTtl = Duration.ofSeconds(60);

        @NotNull
        private Duration bindingCacheTtl = Duration.ofMinutes(10);

        // Giờ trên thiết bị lệch quá mức này so với server thì dùng giờ nhận
        @NotNull
        private Duration maxClockSkew = Duration.ofMinutes(5);

        // Khóa HMAC-SHA512 băm mã thiết bị. DeviceCodeHasher kiểm tra độ dài và dừng khởi động nếu thiếu.
        // Không đổi sau khi đã đăng ký thiết bị: mọi device_code_hash cũ sẽ mất hiệu lực
        private String codeHmacSecret;

        @Valid
        @NotNull
        private Pairing pairing = new Pairing();

        // Số tài khoản tối đa ghép cùng lúc với một thiết bị
        @Min(1)
        private int maxPairingsPerDevice = 3;

        // Phiên sử dụng (giữ thiết bị cho một buổi chạy) quá thời gian này không có bản tin nào thì tự trả
        @NotNull
        private Duration sessionMaxIdle = Duration.ofHours(3);

        @NotNull
        private Duration sessionSweepInterval = Duration.ofMinutes(1);

        // Người vừa kết thúc phiên còn xem tọa độ và nhịp tim trong khoảng này (GET /devices/me/latest)
        @NotNull
        private Duration latestGrace = Duration.ofMinutes(5);

        @Valid
        @NotNull
        private Integrity integrity = new Integrity();

        // Luật IMPOSSIBLE_TRAVEL (app.device.integrity.*), xét với mọi bản tin có GPS, kể cả ngoài buổi chạy
        @Getter
        @Setter
        @NoArgsConstructor
        public static class Integrity {

            // Vị trí mới cách vị trí hợp lệ gần nhất hơn mức này...
            @Min(1)
            private double impossibleTravelMinDistanceM = 1000;

            // ...và tốc độ suy ra lớn hơn mức này thì là "nhảy"
            @Min(1)
            private double impossibleTravelMaxSpeedKmh = 200;

            // Bản tin thứ hai cách điểm nhảy dưới mức này thì xác nhận vị trí mới
            @Min(1)
            private double impossibleTravelConfirmRadiusM = 200;

            @NotNull
            private Duration travelCandidateTtl = Duration.ofMinutes(10);

            @NotNull
            private Duration lastFixTtl = Duration.ofDays(7);

            @NotNull
            private Duration lastFixPersistInterval = Duration.ofSeconds(60);
        }

        @Getter
        @Setter
        @NoArgsConstructor
        public static class Pairing {

            @Min(1)
            private int maxFailedAttempts = 5;

            @NotNull
            private Duration lockDuration = Duration.ofMinutes(15);
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @Validated
    @ConfigurationProperties(prefix = "app.user-service")
    public static class UserServiceClientProperties {

        @NotBlank
        private String baseUrl;

        @NotNull
        private Duration timeout = Duration.ofSeconds(2);
    }
}
