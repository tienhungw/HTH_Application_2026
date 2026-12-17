package DoAn2026.SocialService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Validator.ValidId;
import DoAn2026.SocialService.Dto.Response.SosAlertResponse;
import DoAn2026.SocialService.Service.SosService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping(ApiConstants.API_BASE + "/sos")
@RequiredArgsConstructor
@Tag(name = "SOS", description = "Lịch sử SOS của chính mình. Nút SOS nằm ở Running Service; Social nhận event sos.triggered, "
        + "gửi SMS tới liên hệ khẩn cấp và thông báo cho bạn bè.")
public class SosController {

    private final SosService sosService;
    private final MessageTranslator translator;

    @GetMapping("/alerts")
    @Operation(summary = "Lịch sử SOS", description = "Mới nhất trước, kèm kết quả gửi từng kênh (số điện thoại đã che).")
    public ApiResponse<PageResponse<SosAlertResponse>> alerts(
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(sosService.getMyAlerts(page, size), translator.get("social.sos.alert.list.success"));
    }

    @PostMapping("/alerts/{id}/resolve")
    @Operation(summary = "Tôi đã an toàn",
            description = "Đóng cảnh báo. Liên hệ khẩn cấp đã nhận SMS SOS sẽ nhận SMS báo an toàn; bạn bè nhận thông báo.")
    public ApiResponse<SosAlertResponse> resolve(@PathVariable @ValidId String id) {
        return ApiResponse.success(sosService.resolve(id), translator.get("social.sos.alert.resolved.success"));
    }
}
