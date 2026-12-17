package DoAn2026.DeviceService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.ReasonRequest;
import DoAn2026.Common.Enums.DeviceConnectionStatus;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Validator.ValidId;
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
import DoAn2026.DeviceService.Enums.DeviceStatusAction;
import DoAn2026.DeviceService.Service.AdminDeviceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


/**
 * Gateway đã chặn /api/v1/admin/** với người không phải ADMIN; @PreAuthorize là lớp bảo vệ thứ hai.
 */
@RestController
@RequestMapping(ApiConstants.ADMIN_BASE + "/devices")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Quản trị thiết bị", description = "Đăng ký, tra cứu, gỡ, vô hiệu hóa thiết bị IoT. Chỉ dành cho ADMIN.")
public class AdminDeviceController {

    private final AdminDeviceService adminDeviceService;
    private final MessageTranslator translator;

    @PostMapping
    @Operation(summary = "Đăng ký thiết bị",
            description = "Mã thiết bị là hth-<MAC> firmware in ra Serial. Tạo tài khoản MQTT riêng cho thiết bị; "
                    + "mật khẩu MQTT chỉ hiển thị một lần trong response này, hãy lưu lại ngay. "
                    + "In mã thiết bị lên nhãn dán: người dùng nhập mã này để ghép nối.")
    public ResponseEntity<ApiResponse<DeviceCredentialsResponse>> create(@Valid @RequestBody CreateDeviceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(adminDeviceService.createDevice(request),
                        translator.get("device.admin.create.success")));
    }

    @GetMapping
    @Operation(summary = "Danh sách thiết bị", description = "Tìm theo mã hoặc tên; lọc theo trạng thái và chủ sở hữu.")
    public ApiResponse<PageResponse<AdminDeviceSummaryResponse>> search(
            @Parameter(description = "Từ khóa trong mã thiết bị hoặc tên")
            @RequestParam(required = false) @Size(max = 100, message = "{validation.size.max}") String keyword,
            @RequestParam(required = false) DeviceLifecycleStatus lifecycleStatus,
            @RequestParam(required = false) DeviceConnectionStatus connectionStatus,
            @RequestParam(required = false) @ValidId String ownerUserId,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 100, message = "{validation.max}") int size,
            @Parameter(description = "createdAt, lastSeenAt hoặc deviceCode")
            @RequestParam(defaultValue = "createdAt")
            @Pattern(regexp = "createdAt|lastSeenAt|deviceCode", message = "{device.validation.sort_by.invalid}") String sortBy,
            @Parameter(description = "asc hoặc desc")
            @RequestParam(defaultValue = "desc")
            @Pattern(regexp = "(?i)asc|desc", message = "{device.validation.direction.invalid}") String direction) {
        return ApiResponse.success(adminDeviceService.searchDevices(keyword, lifecycleStatus, connectionStatus,
                ownerUserId, page, size, sortBy, direction), translator.get("device.admin.list.success"));
    }

    @GetMapping("/statistics")
    @Operation(summary = "Thống kê thiết bị", description = "Số lượng theo trạng thái và tỷ lệ thiết bị đang online.")
    public ApiResponse<DeviceStatisticsResponse> statistics() {
        return ApiResponse.success(adminDeviceService.getStatistics(), translator.get("device.admin.statistics.success"));
    }

    @GetMapping("/{deviceId}")
    @Operation(summary = "Chi tiết thiết bị", description = "Kèm dữ liệu cảm biến gần nhất nếu có trong 60 giây qua.")
    public ApiResponse<AdminDeviceDetailResponse> detail(@PathVariable @ValidId String deviceId) {
        return ApiResponse.success(adminDeviceService.getDevice(deviceId), translator.get("device.admin.detail.success"));
    }

    @GetMapping("/{deviceId}/history")
    @Operation(summary = "Lịch sử thiết bị", description = "Qua mọi chủ sở hữu, mới nhất trước.")
    public ApiResponse<PageResponse<DeviceHistoryResponse>> history(
            @PathVariable @ValidId String deviceId,
            @RequestParam(required = false) DeviceHistoryEventType eventType,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 100, message = "{validation.max}") int size) {
        return ApiResponse.success(adminDeviceService.getDeviceHistory(deviceId, eventType, page, size),
                translator.get("device.history.success"));
    }

    @DeleteMapping("/{deviceId}/pairings")
    @Operation(summary = "Gỡ tài khoản khỏi thiết bị",
            description = "Không có userId: gỡ mọi tài khoản đang ghép, thiết bị về trạng thái chưa ai nhận (dùng khi có "
                    + "người nhận nhầm hoặc nhận trộm: mã thiết bị là địa chỉ MAC, không bí mật). Có userId: chỉ gỡ tài "
                    + "khoản đó (giải phóng một chỗ), các tài khoản khác giữ nguyên; tài khoản đó đang dùng thiết bị thì "
                    + "phiên sử dụng cũng kết thúc. Cần lý do. Thay DELETE .../pairing và .../pairings/{userId}.")
    public ApiResponse<AdminDeviceDetailResponse> unpair(@PathVariable @ValidId String deviceId,
                                                         @RequestParam(required = false) @ValidId String userId,
                                                         @Valid @RequestBody ReasonRequest request) {
        String message = userId == null ? "device.admin.unpair.success" : "device.admin_pairing_unpair.success";
        return ApiResponse.success(adminDeviceService.unpair(deviceId, userId, request), translator.get(message));
    }

    @PatchMapping("/{deviceId}/status")
    @Operation(summary = "Vô hiệu hóa / bật lại thiết bị",
            description = "action = DISABLE: broker ngắt kết nối thiết bị ngay, thiết bị không đăng nhập lại được, gỡ mọi "
                    + "tài khoản đang ghép; bắt buộc lý do 5-500 ký tự. action = ENABLE: thiết bị về trạng thái chưa ai "
                    + "nhận và đăng nhập MQTT lại được; lý do tùy chọn. Thay PATCH .../disable và .../enable.")
    public ApiResponse<AdminDeviceDetailResponse> changeStatus(@PathVariable @ValidId String deviceId,
                                                               @Valid @RequestBody DeviceStatusRequest request) {
        String message = request.getAction() == DeviceStatusAction.DISABLE
                ? "device.admin.disable.success" : "device.admin.enable.success";
        return ApiResponse.success(adminDeviceService.changeStatus(deviceId, request), translator.get(message));
    }

    @PostMapping("/{deviceId}/credentials/reset")
    @Operation(summary = "Cấp lại mật khẩu MQTT",
            description = "Không gỡ chủ hiện tại. Thiết bị bị ngắt, phải nạp lại firmware với mật khẩu mới. "
                    + "Mật khẩu mới chỉ hiển thị một lần.")
    public ApiResponse<DeviceCredentialsResponse> resetCredentials(@PathVariable @ValidId String deviceId,
                                                                   @Valid @RequestBody ResetCredentialsRequest request) {
        return ApiResponse.success(adminDeviceService.resetCredentials(deviceId, request),
                translator.get("device.admin.reset.success"));
    }
}
