package DoAn2026.DeviceService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.DeviceService.Dto.Request.PairDeviceRequest;
import DoAn2026.DeviceService.Dto.Response.DeviceHistoryResponse;
import DoAn2026.DeviceService.Dto.Response.LatestTelemetryResponse;
import DoAn2026.DeviceService.Dto.Response.MyDeviceResponse;
import DoAn2026.DeviceService.Enums.DeviceHistoryEventType;
import DoAn2026.DeviceService.Service.MyDeviceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiConstants.API_BASE + "/devices")
@RequiredArgsConstructor
@Tag(name = "Thiết bị của tôi", description = "Nhận, gỡ thiết bị IoT (ESP32 đo nhịp tim + GPS) và xem dữ liệu gần nhất. "
        + "Mỗi người dùng gắn tối đa một thiết bị.")
public class MyDeviceController {

    private final MyDeviceService myDeviceService;
    private final MessageTranslator translator;

    @PostMapping("/pair")
    @Operation(summary = "Nhận thiết bị",
            description = "Nhập mã thiết bị hth-<MAC> in trên nhãn. Sai 5 lần bị khóa 15 phút. "
                    + "Gửi lại khi đã là chủ thiết bị thì trả kết quả như cũ, không báo lỗi.")
    public ApiResponse<MyDeviceResponse> pair(@Valid @RequestBody PairDeviceRequest request) {
        return ApiResponse.success(myDeviceService.pairDevice(request), translator.get("device.pair.success"));
    }

    @GetMapping("/me")
    @Operation(summary = "Thiết bị của tôi",
            description = "Chưa gắn thiết bị thì result = null (không phải lỗi) để app hiển thị nút \"Kết nối thiết bị\".")
    public ApiResponse<MyDeviceResponse> myDevice() {
        return ApiResponse.success(myDeviceService.getMyDevice(), translator.get("device.me.success"));
    }

    @DeleteMapping("/me")
    @Operation(summary = "Gỡ thiết bị", description = "Từ lúc gỡ, dữ liệu từ thiết bị không còn được ghi nhận cho bạn.")
    public ApiResponse<Void> unpair() {
        myDeviceService.unpairMyDevice();
        return ApiResponse.success(null, translator.get("device.unpair.success"));
    }

    @GetMapping("/me/history")
    @Operation(summary = "Lịch sử thiết bị của tôi",
            description = "Gồm cả các thiết bị bạn từng dùng; không thấy lịch sử của chủ cũ. Mới nhất trước.")
    public ApiResponse<PageResponse<DeviceHistoryResponse>> history(
            @Parameter(description = "PAIRED, UNPAIRED, ONLINE, OFFLINE, DISABLED, ENABLED")
            @RequestParam(required = false) DeviceHistoryEventType eventType,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 100, message = "{validation.max}") int size) {
        return ApiResponse.success(myDeviceService.getMyHistory(eventType, page, size),
                translator.get("device.history.success"));
    }

    @GetMapping("/me/latest")
    @Operation(summary = "Dữ liệu cảm biến gần nhất",
            description = "Dùng ở màn hình kết nối thiết bị: app gọi lặp 2-3 giây một lần để thấy nhịp tim và GPS hiện lên. "
                    + "Quá 60 giây không có dữ liệu thì trả lỗi 6009.")
    public ApiResponse<LatestTelemetryResponse> latest() {
        return ApiResponse.success(myDeviceService.getMyLatestTelemetry(), translator.get("device.latest.success"));
    }
}
