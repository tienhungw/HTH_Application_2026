package DoAn2026.DeviceService.Mapper;

import DoAn2026.DeviceService.Dto.Response.AdminDeviceDetailResponse;
import DoAn2026.DeviceService.Dto.Response.AdminDeviceSummaryResponse;
import DoAn2026.DeviceService.Dto.Response.DeviceHistoryResponse;
import DoAn2026.DeviceService.Dto.Response.InternalUserDeviceResponse;
import DoAn2026.DeviceService.Dto.Response.LatestTelemetryResponse;
import DoAn2026.DeviceService.Dto.Response.MyDeviceResponse;
import DoAn2026.DeviceService.Entity.Device;
import DoAn2026.DeviceService.Entity.DeviceHistory;
import DoAn2026.DeviceService.Entity.DevicePairing;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Đổi entity sang DTO để controller không trả entity (tránh lộ deviceCodeHash).
 * lastSeenAt truyền vào vì thiết bị ONLINE lấy từ Redis, không phải cột trong database.
 */
public final class DeviceMapper {
    private DeviceMapper() {}

    /**
     * @param myPairing ghép của người đang xem (pairedAt là lúc người này ghép)
     */
    public static MyDeviceResponse toMyDevice(Device device, LocalDateTime lastSeenAt, DevicePairing myPairing,
                                              long pairedAccountCount, int maxPairings) {
        String me = myPairing == null ? null : myPairing.getUserId();
        return MyDeviceResponse.builder()
                .deviceId(device.getId())
                .deviceCode(device.getDeviceCode())
                .name(device.getName())
                .model(device.getModel())
                .firmwareVersion(device.getFirmwareVersion())
                .connectionStatus(device.getConnectionStatus())
                .lastSeenAt(lastSeenAt)
                .pairedAt(myPairing == null ? null : myPairing.getPairedAt())
                .pairedAccountCount((int) pairedAccountCount)
                .maxPairings(maxPairings)
                .inUseByAnotherAccount(device.isInUseByAnotherAccount(me))
                .inUseByMe(device.isInUseBy(me))
                .build();
    }

    public static InternalUserDeviceResponse toInternal(Device device, LocalDateTime lastSeenAt, String userId) {
        if (device == null) {
            return InternalUserDeviceResponse.builder().paired(false).build();
        }
        return InternalUserDeviceResponse.builder()
                .paired(true)
                .deviceId(device.getId())
                .deviceCode(device.getDeviceCode())
                .connectionStatus(device.getConnectionStatus())
                .lastSeenAt(lastSeenAt)
                .inUseByAnotherAccount(device.isInUseByAnotherAccount(userId))
                .build();
    }

    /**
     * @param firstPairing ghép sớm nhất đang hoạt động: hiển thị ở ownerUserId/pairedAt như bản một chủ trước đây
     */
    public static AdminDeviceSummaryResponse toAdminSummary(Device device, LocalDateTime lastSeenAt, DevicePairing firstPairing,
                                                            String ownerDisplayName, long pairedAccountCount) {
        return AdminDeviceSummaryResponse.builder()
                .deviceId(device.getId())
                .deviceCode(device.getDeviceCode())
                .name(device.getName())
                .model(device.getModel())
                .lifecycleStatus(device.getLifecycleStatus())
                .connectionStatus(device.getConnectionStatus())
                .lastSeenAt(lastSeenAt)
                .ownerUserId(firstPairing == null ? null : firstPairing.getUserId())
                .ownerDisplayName(ownerDisplayName)
                .pairedAt(firstPairing == null ? null : firstPairing.getPairedAt())
                .createdAt(device.getCreatedAt())
                .pairedAccountCount((int) pairedAccountCount)
                .build();
    }

    /**
     * @param pairings ghép đang hoạt động, sớm nhất trước
     * @param displayNames userId -> tên hiển thị (thiếu thì null)
     */
    public static AdminDeviceDetailResponse toAdminDetail(Device device, LocalDateTime lastSeenAt, List<DevicePairing> pairings,
                                                          Map<String, String> displayNames, int maxPairings,
                                                          LatestTelemetryResponse latestTelemetry) {
        DevicePairing first = pairings.isEmpty() ? null : pairings.get(0);
        AdminDeviceDetailResponse.SessionInfo session = !device.hasActiveSession() ? null
                : AdminDeviceDetailResponse.SessionInfo.builder()
                .userId(device.getActiveUserId())
                .displayName(displayNames.get(device.getActiveUserId()))
                .runId(device.getActiveRunId())
                .startedAt(device.getSessionStartedAt())
                .build();
        return AdminDeviceDetailResponse.builder()
                .deviceId(device.getId())
                .deviceCode(device.getDeviceCode())
                .name(device.getName())
                .model(device.getModel())
                .lifecycleStatus(device.getLifecycleStatus())
                .connectionStatus(device.getConnectionStatus())
                .lastSeenAt(lastSeenAt)
                .ownerUserId(first == null ? null : first.getUserId())
                .ownerDisplayName(first == null ? null : displayNames.get(first.getUserId()))
                .pairedAt(first == null ? null : first.getPairedAt())
                .createdAt(device.getCreatedAt())
                .firmwareVersion(device.getFirmwareVersion())
                .createdBy(device.getCreatedBy())
                .updatedAt(device.getUpdatedAt())
                .latestTelemetry(latestTelemetry)
                .pairedAccountCount(pairings.size())
                .maxPairings(maxPairings)
                .pairings(pairings.stream()
                        .map(p -> AdminDeviceDetailResponse.PairingInfo.builder()
                                .userId(p.getUserId())
                                .displayName(displayNames.get(p.getUserId()))
                                .pairedAt(p.getPairedAt())
                                .inUse(device.isInUseBy(p.getUserId()))
                                .build())
                        .toList())
                .currentSession(session)
                .build();
    }

    // Lịch sử cho người dùng: không có userId, performedBy
    public static DeviceHistoryResponse toHistory(DeviceHistory history) {
        return DeviceHistoryResponse.builder()
                .id(history.getId())
                .deviceId(history.getDevice().getId())
                .deviceCode(history.getDevice().getDeviceCode())
                .eventType(history.getEventType())
                .reason(history.getReason())
                .note(history.getNote())
                .createdAt(history.getCreatedAt())
                .build();
    }

    // Lịch sử cho admin: thêm userId, performedBy (không bao giờ dùng cho người dùng)
    public static DeviceHistoryResponse toAdminHistory(DeviceHistory history) {
        return DeviceHistoryResponse.builder()
                .id(history.getId())
                .deviceId(history.getDevice().getId())
                .deviceCode(history.getDevice().getDeviceCode())
                .eventType(history.getEventType())
                .reason(history.getReason())
                .note(history.getNote())
                .createdAt(history.getCreatedAt())
                .userId(history.getUserId())
                .performedBy(history.getPerformedBy())
                .build();
    }
}
