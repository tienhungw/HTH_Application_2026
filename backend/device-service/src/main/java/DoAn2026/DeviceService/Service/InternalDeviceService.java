package DoAn2026.DeviceService.Service;

import DoAn2026.DeviceService.Dto.Request.InternalSessionRequest;
import DoAn2026.DeviceService.Dto.Response.InternalDeviceAnomalyResponse;
import DoAn2026.DeviceService.Dto.Response.InternalUserDeviceResponse;

import java.time.LocalDateTime;
import java.util.List;

public interface InternalDeviceService {

    // Không gắn thiết bị thì paired = false, không ném lỗi
    InternalUserDeviceResponse getUserDevice(String userId);

    // Giữ thiết bị cho buổi chạy; thiết bị đang được tài khoản khác giữ thì DEVICE_IN_USE (6016)
    void acquireSession(String deviceId, InternalSessionRequest request);

    // Trả thiết bị khi buổi chạy kết thúc; gọi lại nhiều lần không có tác dụng phụ
    void releaseSession(String deviceId, String runId);

    // Các lần IMPOSSIBLE_TRAVEL của thiết bị trong khoảng thời gian
    List<InternalDeviceAnomalyResponse> findAnomalies(String deviceId, LocalDateTime from, LocalDateTime to);
}
