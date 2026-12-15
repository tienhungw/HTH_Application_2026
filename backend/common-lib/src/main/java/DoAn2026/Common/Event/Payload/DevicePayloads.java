package DoAn2026.Common.Event.Payload;

import DoAn2026.Common.Enums.DeviceConnectionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Payload của các event do Device Service phát.
 * Đây là hợp đồng giữa các service (kể cả service Python): không tự ý đổi tên trường.
 */
public final class DevicePayloads {
    private DevicePayloads() {}

    // device.telemetry-received: một bản tin cảm biến của thiết bị đang có người dùng (phiên sử dụng giữ cho một buổi
    // chạy). userId = người đang dùng, cũng là key Kafka. Không ai dùng thì không phát. Trường đo thiếu thì null
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TelemetryReceivedPayload {
        private String userId;
        private String deviceId;
        private String deviceCode;
        private Double heartRate;
        private Double latitude;
        private Double longitude;
        // Giờ đo trên thiết bị (đã kiểm tra lệch giờ); receivedAt là giờ server nhận
        private LocalDateTime recordedAt;
        private LocalDateTime receivedAt;
    }

    // device.status-changed: thiết bị đang có người dùng chuyển ONLINE <-> OFFLINE; userId = người đang dùng
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DeviceStatusChangedPayload {
        private String userId;
        private String deviceId;
        private String deviceCode;
        private DeviceConnectionStatus status;
        private String reason;
        private LocalDateTime lastSeenAt;
        private LocalDateTime changedAt;
    }

    // device.location-anomaly: IMPOSSIBLE_TRAVEL khi thiết bị đang có người dùng. Hai bản tin liên tiếp đã xác nhận vị trí mới
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class LocationAnomalyPayload {
        private String deviceId;
        private String deviceCode;
        private String userId;
        private String runId;
        private double fromLatitude;
        private double fromLongitude;
        private LocalDateTime fromAt;
        private double toLatitude;
        private double toLongitude;
        private LocalDateTime toAt;
        private double distanceMeters;
        private double speedKmh;
        private LocalDateTime detectedAt;
    }
}
