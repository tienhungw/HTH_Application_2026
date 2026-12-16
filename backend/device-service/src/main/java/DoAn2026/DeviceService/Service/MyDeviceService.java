package DoAn2026.DeviceService.Service;

import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.DeviceService.Dto.Request.PairDeviceRequest;
import DoAn2026.DeviceService.Dto.Response.DeviceHistoryResponse;
import DoAn2026.DeviceService.Dto.Response.LatestTelemetryResponse;
import DoAn2026.DeviceService.Dto.Response.MyDeviceResponse;
import DoAn2026.DeviceService.Enums.DeviceHistoryEventType;

/**
 * Các thao tác của người dùng đã đăng nhập trên thiết bị của chính mình.
 */
public interface MyDeviceService {

    MyDeviceResponse pairDevice(PairDeviceRequest request);

    // null nếu chưa gắn thiết bị nào
    MyDeviceResponse getMyDevice();

    void unpairMyDevice();

    PageResponse<DeviceHistoryResponse> getMyHistory(DeviceHistoryEventType eventType, int page, int size);

    LatestTelemetryResponse getMyLatestTelemetry();
}
