package DoAn2026.SocialService.Configuration;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.time.Period;

/**
 * Các nhóm cấu hình của Social trong application.yaml. Đăng ký bean ở SocialConfig.
 */
public final class SocialServiceProperties {
    private SocialServiceProperties() {}

    /**
     * Thiếu public key thì service vẫn chạy, chỉ mọi kết nối STOMP bị từ chối (REST đã được Gateway xác thực).
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @ConfigurationProperties(prefix = "app.jwt")
    public static class JwtProperties {
        private String publicKey;
    }

    // Không bắt buộc: thiếu cấu hình thì các API upload trả MEDIA_UPLOAD_UNAVAILABLE
    @Getter
    @Setter
    @NoArgsConstructor
    @ConfigurationProperties(prefix = "app.cloudinary")
    public static class CloudinaryProperties extends DoAn2026.Common.Media.CloudinaryProperties {
        private String chatFolderPrefix = "doan2026/chat";
        private String articleFolderPrefix = "doan2026/articles";
        private String reportFolderPrefix = "doan2026/reports";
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

    // Tắt cho tới khi Running Service có API /internal/runs/{runId}/share-summary
    @Getter
    @Setter
    @NoArgsConstructor
    @Validated
    @ConfigurationProperties(prefix = "app.running-service")
    public static class RunningServiceClientProperties {
        private boolean enabled;
        @NotBlank
        private String baseUrl;
        @NotNull
        private Duration timeout = Duration.ofSeconds(2);
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @Validated
    @ConfigurationProperties(prefix = "app.push")
    public static class PushProperties {
        public static final String PROVIDER_EXPO = "EXPO";

        // LOG (chỉ ghi log, khi dev) hoặc EXPO
        @NotBlank
        private String provider = "LOG";
        private String expoAccessToken;
        // Social không biết ngôn ngữ của từng người nên push render bằng một ngôn ngữ chung
        @NotBlank
        private String defaultLanguage = "vi";
        @Min(1)
        private int maxTokensPerUser = 5;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @Validated
    @ConfigurationProperties(prefix = "app.sms")
    public static class SmsProperties {
        public static final String PROVIDER_ESMS = "ESMS";
        public static final String PROVIDER_ANDROID_GATEWAY = "ANDROID_GATEWAY";

        // LOG (chỉ ghi log), ESMS hoặc ANDROID_GATEWAY (gửi bằng SIM của điện thoại Android)
        @NotBlank
        private String provider = "LOG";
        private String apiKey;
        private String secretKey;
        // true: eSMS nhận request nhưng không gửi tới máy, không trừ tiền (thử cấu hình)
        private boolean sandbox;
        @NotBlank
        private String baseUrl = "https://rest.esms.vn";
        // Chỉ dùng cho ANDROID_GATEWAY: địa chỉ và tài khoản hiện trong mục Local Server của app
        private String gatewayUrl;
        private String gatewayUsername;
        private String gatewayPassword;
        // SIM dùng để gửi khi máy có nhiều SIM (1 là SIM đầu tiên); trống thì app tự chọn
        @Min(1)
        @Max(3)
        private Integer gatewaySim;
        // Chờ điện thoại báo đã gửi hay lỗi tối đa bao lâu
        @NotNull
        private Duration gatewayStatusWait = Duration.ofSeconds(6);
        @NotNull
        private Duration timeout = Duration.ofSeconds(5);
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @Validated
    @ConfigurationProperties(prefix = "app.social")
    public static class SocialProperties {
        @Min(1)
        private int maxFriends = 1000;
        @Min(1)
        private int maxPendingSentRequests = 100;
        @Min(1)
        @Max(2000)
        private int messageMaxLength = 2000;
        @Min(1)
        @Max(60)
        private int voiceMaxSeconds = 60;
        @NotNull
        private Duration recallWindow = Duration.ofMinutes(15);
        @NotNull
        private Duration runInvitationDefaultTtl = Duration.ofHours(24);
        @NotNull
        private Period runInvitationMaxScheduleAhead = Period.ofDays(7);
        // Hẹn giờ chạy phải cách hiện tại ít nhất chừng này để người được mời kịp đọc thông báo
        @NotNull
        private Duration runInvitationMinScheduleAhead = Duration.ofMinutes(5);
        @NotNull
        private Period notificationRetention = Period.ofDays(90);
        @Min(1)
        private int reportsPerDay = 10;
        @NotNull
        private Duration stompHeartbeat = Duration.ofSeconds(10);
    }
}
