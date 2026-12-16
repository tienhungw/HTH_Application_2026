package DoAn2026.DeviceService.Service;

import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.ReasonRequest;
import DoAn2026.Common.Enums.DeviceConnectionStatus;
import DoAn2026.DeviceService.Dto.Request.CreateDeviceRequest;
import DoAn2026.DeviceService.Dto.Request.DeviceStatusRequest;
import DoAn2026.DeviceService.Dto.Request.ResetCredentialsRequest;
import DoAn2026.DeviceService.Dto.Response.AdminDeviceDetailResponse;
import DoAn2026.DeviceService.Dto.Response.AdminDeviceSummaryResponse;
import DoAn2026.DeviceService.Dto.Response.DeviceCredentialsResponse;
import DoAn2026.DeviceService.Dto.Response.DeviceHistoryResponse;
import DoAn2026.DeviceService.Dto.Response.DeviceStatisticsResponse;
import DoAn2026.DeviceService.Enums.DeviceHistoryEventType;
import DoAn2026.DeviceService.Enums.DeviceLifecycleStatus;


public interface AdminDeviceService {

    DeviceCredentialsResponse createDevice(CreateDeviceRequest request);

    PageResponse<AdminDeviceSummaryResponse> searchDevices(String keyword, DeviceLifecycleStatus lifecycleStatus,
                                                           DeviceConnectionStatus connectionStatus, String ownerUserId,
                                                           int page, int size, String sortBy, String direction);

    AdminDeviceDetailResponse getDevice(String deviceId);

    PageResponse<DeviceHistoryResponse> getDeviceHistory(String deviceId, DeviceHistoryEventType eventType,
                                                              int page, int size);

    DeviceStatisticsResponse getStatistics();

    /**
     * Gỡ ghép. userId null: gỡ mọi tài khoản đang ghép; có userId: chỉ gỡ tài khoản đó (giải phóng một chỗ).
     */
    AdminDeviceDetailResponse unpair(String deviceId, String userId, ReasonRequest request);

    // DISABLE: vô hiệu hóa, gỡ mọi ghép; ENABLE: bật lại
    AdminDeviceDetailResponse changeStatus(String deviceId, DeviceStatusRequest request);

    DeviceCredentialsResponse resetCredentials(String deviceId, ResetCredentialsRequest request);
}
