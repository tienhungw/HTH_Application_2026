package DoAn2026.DeviceService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Validator.ValidId;
import DoAn2026.DeviceService.Dto.Request.InternalSessionRequest;
import DoAn2026.DeviceService.Dto.Response.InternalDeviceAnomalyResponse;
import DoAn2026.DeviceService.Dto.Response.InternalUserDeviceResponse;
import DoAn2026.DeviceService.Service.InternalDeviceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Chỉ service khác gọi, cần header X-Internal-Token. Gateway không bao giờ cho /internal ra ngoài.
 */
@RestController
@RequestMapping(ApiConstants.INTERNAL_BASE + "/devices")
@RequiredArgsConstructor
@Tag(name = "Nội bộ", description = "API cho service khác gọi, yêu cầu X-Internal-Token")
public class InternalDeviceController {

    private final InternalDeviceService internalDeviceService;
    private final MessageTranslator translator;

    @GetMapping("/users/{userId}")
    @Operation(summary = "Thiết bị của một người dùng",
            description = "Running Service gọi lúc bắt đầu buổi chạy để quyết định lấy GPS từ thiết bị hay điện thoại. "
                    + "Không gắn thiết bị thì paired = false.")
    public ApiResponse<InternalUserDeviceResponse> userDevice(@PathVariable @ValidId String userId) {
        return ApiResponse.success(internalDeviceService.getUserDevice(userId), translator.get("device.internal.success"));
    }

    @PostMapping("/{deviceId}/sessions")
    @Operation(summary = "Giữ thiết bị cho buổi chạy",
            description = "Running Service gọi khi bắt đầu chạy. Từ lúc này bản tin cảm biến thuộc về userId. "
                    + "Thiết bị đang được tài khoản khác giữ: 409 DEVICE_IN_USE (6016). Gọi lại cùng runId không lỗi.")
    public ApiResponse<Void> acquireSession(@PathVariable @ValidId String deviceId,
                                            @Valid @RequestBody InternalSessionRequest request) {
        internalDeviceService.acquireSession(deviceId, request);
        return ApiResponse.success(null, translator.get("device.internal.session_acquired"));
    }

    @DeleteMapping("/{deviceId}/sessions/{runId}")
    @Operation(summary = "Trả thiết bị",
            description = "Running Service gọi sau khi buổi chạy kết thúc (mọi cách). Thiết bị không còn giữ cho runId "
                    + "thì không làm gì.")
    public ApiResponse<Void> releaseSession(@PathVariable @ValidId String deviceId, @PathVariable @ValidId String runId) {
        internalDeviceService.releaseSession(deviceId, runId);
        return ApiResponse.success(null, translator.get("device.internal.session_released"));
    }

    @GetMapping("/{deviceId}/anomalies")
    @Operation(summary = "Lịch sử vị trí bất thường của thiết bị",
            description = "Các lần IMPOSSIBLE_TRAVEL (kể cả ngoài buổi chạy) trong [from, to]. Running Service dùng cho "
                    + "trang admin xem xét buổi chạy.")
    public ApiResponse<List<InternalDeviceAnomalyResponse>> anomalies(@PathVariable @ValidId String deviceId,
                                                                     @RequestParam LocalDateTime from,
                                                                     @RequestParam LocalDateTime to) {
        return ApiResponse.success(internalDeviceService.findAnomalies(deviceId, from, to),
                translator.get("device.internal.success"));
    }
}
