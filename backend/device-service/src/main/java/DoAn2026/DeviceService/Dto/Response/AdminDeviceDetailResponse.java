package DoAn2026.DeviceService.Dto.Response;

import DoAn2026.Common.Enums.DeviceConnectionStatus;
import DoAn2026.DeviceService.Enums.DeviceLifecycleStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Chi tiết thiết bị dành cho quản trị viên")
public class AdminDeviceDetailResponse {

    @Schema(format = "uuid")
    private String deviceId;
    private String deviceCode;
    private String name;
    private String model;
    private DeviceLifecycleStatus lifecycleStatus;
    private DeviceConnectionStatus connectionStatus;
    private LocalDateTime lastSeenAt;
    @Schema(format = "uuid")
    private String ownerUserId;
    private String ownerDisplayName;
    private LocalDateTime pairedAt;
    private LocalDateTime createdAt;

    private String firmwareVersion;
    @Schema(format = "uuid")
    private String createdBy;
    private LocalDateTime updatedAt;

    @Schema(description = "null nếu 60 giây gần đây không có dữ liệu")
    private LatestTelemetryResponse latestTelemetry;

    @Schema(description = "Số tài khoản đang ghép / tối đa")
    private int pairedAccountCount;
    private int maxPairings;

    @Schema(description = "Các tài khoản đang ghép, ghép sớm nhất trước")
    private List<PairingInfo> pairings;

    @Schema(description = "Phiên sử dụng hiện tại (người đang dùng thiết bị cho một buổi chạy); null nếu không ai dùng")
    private SessionInfo currentSession;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PairingInfo {
        @Schema(format = "uuid")
        private String userId;
        private String displayName;
        private LocalDateTime pairedAt;
        private boolean inUse;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SessionInfo {
        @Schema(format = "uuid")
        private String userId;
        private String displayName;
        @Schema(format = "uuid")
        private String runId;
        private LocalDateTime startedAt;
    }
}
