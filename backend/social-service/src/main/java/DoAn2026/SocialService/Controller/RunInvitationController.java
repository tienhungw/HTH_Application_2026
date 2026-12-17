package DoAn2026.SocialService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.SocialService.Dto.Request.CreateRunInvitationRequest;
import DoAn2026.SocialService.Dto.Request.RespondRequest;
import DoAn2026.SocialService.Dto.Response.RunInvitationResponse;
import DoAn2026.SocialService.Enums.ListDirection;
import DoAn2026.SocialService.Enums.RespondAction;
import DoAn2026.SocialService.Enums.RunInvitationStatus;
import DoAn2026.SocialService.Service.RunInvitationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping(ApiConstants.API_BASE + "/run-invitations")
@RequiredArgsConstructor
@Tag(name = "Mời chạy cùng", description = "Mời bạn bè chạy cùng. Chỉ là lời mời kèm thông báo: mỗi người vẫn chạy buổi của mình.")
public class RunInvitationController {

    private final RunInvitationService runInvitationService;
    private final MessageTranslator translator;

    @PostMapping
    @Operation(summary = "Gửi lời mời chạy",
            description = "Chỉ mời được bạn bè; mỗi người chỉ một lời mời đang chờ tới cùng một người. "
                    + "Hẹn giờ (tùy chọn) phải sau hiện tại ít nhất 5 phút và trong vòng 7 ngày.")
    public ResponseEntity<ApiResponse<RunInvitationResponse>> create(@Valid @RequestBody CreateRunInvitationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(runInvitationService.createInvitation(request),
                        translator.get("social.run_invitation.sent.success")));
    }

    @GetMapping
    @Operation(summary = "Lời mời chạy đã nhận / đã gửi",
            description = "direction = RECEIVED (mặc định) hoặc SENT; lọc theo trạng thái (tùy chọn), mới nhất trước. "
                    + "Thay GET /run-invitations/received và /run-invitations/sent.")
    public ApiResponse<PageResponse<RunInvitationResponse>> list(
            @RequestParam(defaultValue = "RECEIVED") ListDirection direction,
            @RequestParam(required = false) RunInvitationStatus status,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        PageResponse<RunInvitationResponse> result = direction == ListDirection.SENT
                ? runInvitationService.getSent(status, page, size)
                : runInvitationService.getReceived(status, page, size);
        return ApiResponse.success(result, translator.get("social.run_invitation.list.success"));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Đồng ý / từ chối lời mời chạy",
            description = "Chỉ người được mời. action = ACCEPT: quá hạn thì lời mời chuyển EXPIRED; DECLINE: từ chối. "
                    + "Thay POST .../accept và .../decline.")
    public ApiResponse<RunInvitationResponse> respond(@PathVariable @Positive(message = "{validation.id.positive}") Long id, @Valid @RequestBody RespondRequest request) {
        if (request.getAction() == RespondAction.ACCEPT) {
            return ApiResponse.success(runInvitationService.accept(id),
                    translator.get("social.run_invitation.accepted.success"));
        }
        return ApiResponse.success(runInvitationService.decline(id), translator.get("social.run_invitation.declined.success"));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Hủy lời mời chạy", description = "Chỉ người mời, khi lời mời còn đang chờ.")
    public ApiResponse<RunInvitationResponse> cancel(@PathVariable @Positive(message = "{validation.id.positive}") Long id) {
        return ApiResponse.success(runInvitationService.cancel(id), translator.get("social.run_invitation.cancelled.success"));
    }
}
