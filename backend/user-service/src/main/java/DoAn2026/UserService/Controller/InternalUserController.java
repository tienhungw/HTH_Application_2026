package DoAn2026.UserService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Validator.ValidId;
import DoAn2026.UserService.Dto.Request.UserSummariesRequest;
import DoAn2026.UserService.Dto.Response.BodyMetricsResponse;
import DoAn2026.UserService.Dto.Response.EmergencyContactResponse;
import DoAn2026.UserService.Dto.Response.UserSummaryResponse;
import DoAn2026.UserService.Service.InternalUserService;
import DoAn2026.Common.Utils.MessageTranslator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * API nội bộ giữa các service. Gateway không định tuyến tới /internal/**; InternalTokenFilter
 * của common-lib kiểm tra header X-Internal-Token.
 */
@RestController
@RequestMapping(ApiConstants.INTERNAL_BASE + "/users")
@RequiredArgsConstructor
@Tag(name = "Nội bộ", description = "Chỉ dành cho service khác, cần header X-Internal-Token")
public class InternalUserController {

    private final InternalUserService internalUserService;
    private final MessageTranslator translator;

    @GetMapping("/{userId}/body-metrics")
    @Operation(summary = "Chỉ số cơ thể", description = "Giới tính, chiều cao, cân nặng, tuổi, mã bệnh lý (cho Route / Running).")
    public ApiResponse<BodyMetricsResponse> bodyMetrics(@PathVariable @ValidId String userId) {
        return ApiResponse.success(internalUserService.getBodyMetrics(userId), translator.get("user.internal.success"));
    }

    @GetMapping("/{userId}/default-emergency-contact")
    @Operation(summary = "Liên hệ khẩn cấp mặc định", description = "Dùng khi phát SOS / cảnh báo sức khỏe.")
    public ApiResponse<EmergencyContactResponse> defaultEmergencyContact(@PathVariable @ValidId String userId) {
        return ApiResponse.success(internalUserService.getDefaultEmergencyContact(userId), translator.get("user.internal.success"));
    }

    @PostMapping("/summaries")
    @Operation(summary = "Thông tin rút gọn nhiều người dùng", description = "Tối đa 100 id; id không tồn tại bị bỏ qua.")
    public ApiResponse<List<UserSummaryResponse>> summaries(@Valid @RequestBody UserSummariesRequest request) {
        return ApiResponse.success(internalUserService.getSummaries(request.getUserIds()), translator.get("user.internal.success"));
    }
}
