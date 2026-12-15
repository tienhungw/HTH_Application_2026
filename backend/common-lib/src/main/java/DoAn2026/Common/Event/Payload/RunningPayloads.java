package DoAn2026.Common.Event.Payload;

import DoAn2026.Common.Enums.RunIntegrityStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Payload của các event do Running Service phát.
 * Đây là hợp đồng giữa các service (kể cả service Python): không tự ý đổi tên trường.
 */
public final class RunningPayloads {
    private RunningPayloads() {}

    // run.completed
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RunCompletedPayload {
        private String runId;
        private String userId;
        private long distanceMeters;
        private long durationSeconds;
        private LocalDateTime startedAt;
        private LocalDateTime endedAt;
        // Thêm cho chống gian lận (consumer cũ bỏ qua): buổi SUSPECTED vẫn được tính như thường
        private RunIntegrityStatus integrityStatus;
        // Quãng đường nằm trong các khoảng nghi ngờ / tổng quãng đường (0..1)
        private BigDecimal suspectedRatio;
        // Mã lý do: IMPOSSIBLE_TRAVEL, SUSTAINED_HIGH_SPEED, SPEED_HEART_RATE_MISMATCH, FREQUENT_JUMPS, UNREALISTIC_PACE
        private List<String> integrityReasons;
    }

    // run.rated: mỗi lần lưu (tạo hoặc sửa) phát một bản; Route lấy bản mới nhất theo runId
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RunRatedPayload {
        private String runId;
        private String userId;
        private String routeId;
        private String routeRequestId;
        private int rating;
        private List<String> tags;
        private BigDecimal completionRatio;
        private boolean counted;
        private long distanceMeters;
        private LocalDateTime ratedAt;
    }

    // health.alert-raised: alertType HIGH_HEART_RATE | LOW_HEART_RATE
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class HealthAlertRaisedPayload {
        private String alertId;
        private String userId;
        private String runId;
        private String alertType;
        private Integer heartRate;
        private Integer threshold;
        private Double latitude;
        private Double longitude;
        private LocalDateTime raisedAt;
    }

    // sos.triggered: runId và note có thể null; note tối đa 200 ký tự
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SosTriggeredPayload {
        private String sosId;
        private String userId;
        private String runId;
        private Double latitude;
        private Double longitude;
        private String note;
        private LocalDateTime triggeredAt;
    }

    // run.integrity-flagged: buổi chạy bị gắn cờ nghi gian lận (lúc kết thúc, hoặc sau đó khi có IMPOSSIBLE_TRAVEL đến muộn).
    // Running không biết sự kiện CLB nào đã tính buổi này: club-service tự tra theo runId
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RunIntegrityFlaggedPayload {
        private String runId;
        private String userId;
        private List<String> reasons;
        private BigDecimal suspectedRatio;
        private long suspectedDistanceMeters;
        private long distanceMeters;
        // Đã phát run.completed (đủ điều kiện tính thành tích)
        private boolean counted;
        private LocalDateTime flaggedAt;
    }

    // run.integrity-reviewed: admin kết luận. Consumer dùng previousStatus -> newStatus để cộng/trừ đúng một lần
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RunIntegrityReviewedPayload {
        private String runId;
        private String userId;
        private RunIntegrityStatus previousStatus;
        private RunIntegrityStatus newStatus;
        private boolean counted;
        private long distanceMeters;
        private List<String> reasons;
        private String reviewedBy;
        private String note;
        private LocalDateTime reviewedAt;
    }
}
