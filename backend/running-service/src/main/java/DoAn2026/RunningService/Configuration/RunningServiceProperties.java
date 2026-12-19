package DoAn2026.RunningService.Configuration;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Các nhóm cấu hình của Running trong application.yaml. Đăng ký bean ở RunningConfig.
 */
public final class RunningServiceProperties {
    private RunningServiceProperties() {}

    @Getter
    @Setter
    @NoArgsConstructor
    @ConfigurationProperties(prefix = "app.jwt")
    public static class JwtProperties {
        private String publicKey;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @Validated
    public abstract static class ClientProperties {
        @NotBlank
        private String baseUrl;
        @NotNull
        private Duration timeout = Duration.ofSeconds(2);
    }

    @Validated
    @ConfigurationProperties(prefix = "app.device-service")
    public static class DeviceServiceClientProperties extends ClientProperties {}

    @Validated
    @ConfigurationProperties(prefix = "app.user-service")
    public static class UserServiceClientProperties extends ClientProperties {}

    @Validated
    @ConfigurationProperties(prefix = "app.route-service")
    public static class RouteServiceClientProperties extends ClientProperties {}

    // Social Service: kiểm tra bạn bè trước khi cho xem buổi chạy của người khác
    @Validated
    @ConfigurationProperties(prefix = "app.social-service")
    public static class SocialServiceClientProperties extends ClientProperties {}

    @Getter
    @Setter
    @NoArgsConstructor
    @Validated
    @ConfigurationProperties(prefix = "app.running")
    public static class RunningProperties {
        @Positive
        private double maxSegmentSpeedKmh = 30;
        @DecimalMin("0")
        private double minSegmentDistanceM = 2;
        @NotNull
        private Duration maxGapForDistance = Duration.ofSeconds(60);
        @NotNull
        private Duration paceWindow = Duration.ofSeconds(30);
        @NotNull
        private Duration livePushInterval = Duration.ofSeconds(5);
        @Positive
        private double arrivalRadiusM = 10;
        @DecimalMin("0")
        @DecimalMax("1")
        private double arrivalMinProgress = 0.95;
        @Positive
        private double arrivalFallbackRadiusM = 25;
        @DecimalMin("0")
        private double minCountedDistanceM = 100;
        @NotNull
        private Duration minCountedDuration = Duration.ofSeconds(60);
        @NotNull
        private Duration abandonPausedAfter = Duration.ofHours(2);
        @NotNull
        private Duration abandonNoDataAfter = Duration.ofMinutes(30);
        @NotNull
        private Duration liveTtl = Duration.ofHours(6);
        @Min(100)
        private int maxSharePolylineLength = 5000;
        // Số điểm tối đa của đường đã chạy trả về khi mở lại app (API 2)
        @Min(2)
        private int maxSessionTrackPoints = 2000;
        @NotNull
        private Duration stompHeartbeat = Duration.ofSeconds(10);
        @Valid
        private HeartRateProperties heartRate = new HeartRateProperties();
        @Valid
        private SosProperties sos = new SosProperties();
        @Valid
        private RatingProperties rating = new RatingProperties();
        // Bản đồ nhỏ "lần chạy gần nhất" ở trang chủ
        @Min(2)
        private int homeTrackMaxPoints = 200;
        @Min(10)
        private int heartRateSeriesMaxPoints = 600;
        // Trả thiết bị (Device Service) sau khi buổi chạy kết thúc: thử lại với thời gian chờ tăng gấp đôi
        @Min(1)
        private int deviceReleaseMaxAttempts = 5;
        @NotNull
        private Duration deviceReleaseInitialBackoff = Duration.ofSeconds(2);
        @Valid
        private IntegrityProperties integrity = new IntegrityProperties();
        @Valid
        private TrackProperties track = new TrackProperties();
    }

    // Cảnh báo gian lận (app.running.integrity.*): chỉ gắn cờ, không đổi quãng đường hay thành tích
    @Getter
    @Setter
    @NoArgsConstructor
    public static class IntegrityProperties {
        // Cửa sổ trượt tính tốc độ và nhịp tim trung bình (các điểm được chấp nhận)
        @NotNull
        private Duration window = Duration.ofSeconds(60);
        // Cửa sổ ngắn hơn mức này (mới bắt đầu, vừa tiếp tục) thì chưa đánh giá
        @NotNull
        private Duration minWindowSpan = Duration.ofSeconds(30);
        // SUSTAINED_HIGH_SPEED: tốc độ trung bình trượt > ngưỡng liên tục >= khoảng này
        @Positive
        private double sustainedSpeedKmh = 20;
        @NotNull
        private Duration sustainedMinDuration = Duration.ofSeconds(60);
        // SPEED_HEART_RATE_MISMATCH: tốc độ > ngưỡng và nhịp tim TB < min(mismatchMaxHeartRate,
        // mismatchMaxHeartRateRatio x nhịp tim tối đa 220 - tuổi), cần đủ số mẫu nhịp tim hợp lệ
        @Positive
        private double mismatchSpeedKmh = 14;
        @Positive
        private double mismatchMaxHeartRate = 100;
        @DecimalMin("0")
        @DecimalMax("1")
        private double mismatchMaxHeartRateRatio = 0.5;
        @Min(1)
        private int mismatchMinHeartRateSamples = 20;
        // FREQUENT_JUMPS: điểm bị loại JUMP > tỉ lệ này của số điểm có GPS và >= số điểm tối thiểu
        @DecimalMin("0")
        @DecimalMax("1")
        private double frequentJumpsRatio = 0.10;
        @Min(1)
        private int frequentJumpsMinPoints = 10;
        // UNREALISTIC_PACE: nhịp độ TB cả buổi nhanh hơn (giây/km) với quãng đường đủ dài. 170 s/km = 2:50/km
        @Min(1)
        private int unrealisticPaceSecondsPerKm = 170;
        @DecimalMin("0")
        private double unrealisticPaceMinDistanceM = 1000;
        // Mỗi lý do cảnh báo realtime tối đa một lần trong khoảng này
        @NotNull
        private Duration warningCooldown = Duration.ofMinutes(5);
    }

    /**
     * Lưu điểm GPS (README mục "Lưu điểm GPS"): Redis giữ đủ điểm của buổi đang chạy, database chỉ lưu điểm mốc; lúc kết
     * thúc lưu bản tóm tắt; điểm chi tiết bị xóa sau retention.
     */
    @Getter
    @Setter
    @NoArgsConstructor
    public static class TrackProperties {
        @Valid
        private KeyframeProperties keyframe = new KeyframeProperties();
        @DecimalMin("0")
        private double simplifyToleranceM = 3;
        @NotNull
        private Duration heartRateSeriesInterval = Duration.ofSeconds(15);
        private boolean retentionEnabled = true;
        @NotBlank
        private String retentionCron = "0 15 3 * * *";
        @NotBlank
        private String retentionZone = "Asia/Ho_Chi_Minh";
        @NotNull
        private Duration retention = Duration.ofDays(30);
        @NotNull
        private Duration retentionSuspected = Duration.ofDays(180);
        @NotNull
        private Duration retentionConfirmedCheat = Duration.ofDays(180);
        @Min(1)
        private int retentionBatchSize = 5000;
        // Số buổi chạy xử lý mỗi vòng (dựng chuỗi nhịp tim còn thiếu, chọn buổi để xóa điểm)
        @Min(1)
        private int retentionRunBatch = 200;
        @NotNull
        private Duration retentionLockTtl = Duration.ofHours(1);
    }

    @Getter
    @Setter
    @NoArgsConstructor
    public static class KeyframeProperties {
        @NotNull
        private Duration minInterval = Duration.ofSeconds(10);
        @DecimalMin("0")
        private double minDistanceM = 20;
        @DecimalMin("0")
        private double minHeadingChangeDeg = 30;
        // Chỉ so hướng khi đã cách điểm mốc ít nhất chừng này (nhiễu GPS vài mét làm hướng nhảy lung tung)
        @DecimalMin("0")
        private double headingMinDistanceM = 8;
        @Min(1)
        private int minHeartRateChange = 10;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    public static class HeartRateProperties {
        @DecimalMin("0.5")
        @DecimalMax("1")
        private double maxRatio = 0.90;
        @DecimalMin("0.5")
        @DecimalMax("1")
        private double maxRatioHeartCondition = 0.80;
        @Min(100)
        private int defaultThreshold = 170;
        @NotNull
        private Duration sustain = Duration.ofSeconds(20);
        @NotNull
        private Duration sampleGapReset = Duration.ofSeconds(6);
        @NotNull
        private Duration alertWindow = Duration.ofSeconds(10);
        @NotNull
        private Duration ackGrace = Duration.ofSeconds(3);
        @NotNull
        private Duration muteAfterAck = Duration.ofMinutes(2);
        @NotNull
        private Duration cooldownAfterMiss = Duration.ofMinutes(1);
        @Min(1)
        private int maxConsecutiveMisses = 5;
        @NotNull
        private Duration deadlineSweepInterval = Duration.ofSeconds(1);
        // Lưới an toàn: ALERTING quá deadline + ack-grace thêm khoảng này (≈ 2 × deadline-sweep-interval) thì mẫu nhịp tim
        // tự đối chiếu database (RunSafetyServiceImpl.recoverOverdueAlert)
        @NotNull
        private Duration staleAlertMargin = Duration.ofSeconds(2);
    }

    @Getter
    @Setter
    @NoArgsConstructor
    public static class SosProperties {
        @NotNull
        private Duration duplicateWindow = Duration.ofSeconds(60);
        @NotNull
        private Duration deviceLocationMaxAge = Duration.ofMinutes(2);
    }

    @Getter
    @Setter
    @NoArgsConstructor
    public static class RatingProperties {
        @NotNull
        private Duration editableFor = Duration.ofHours(24);
    }
}
