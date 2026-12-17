package DoAn2026.ClubService.Controller;

import DoAn2026.ClubService.Dto.Request.InviteMemberRequest;
import DoAn2026.ClubService.Dto.Request.RespondRequest;
import DoAn2026.ClubService.Dto.Response.InvitationResponse;
import DoAn2026.ClubService.Enums.InvitationStatus;
import DoAn2026.ClubService.Enums.RespondAction;
import DoAn2026.ClubService.Service.ClubInvitationService;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Validator.ValidId;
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
@RequestMapping(ApiConstants.API_BASE + "/clubs")
@RequiredArgsConstructor
@Tag(name = "Club Invitation", description = "Thành viên mời bạn bè vào câu lạc bộ; người được mời đồng ý là vào luôn.")
public class ClubInvitationController {

    private final ClubInvitationService invitationService;
    private final MessageTranslator translator;

    @PostMapping("/{clubId}/invitations")
    @Operation(summary = "Mời bạn bè vào CLB (Member)",
            description = "Chỉ mời được bạn bè (kiểm tra bên Social). Lời mời hết hạn sau 7 ngày.")
    public ResponseEntity<ApiResponse<InvitationResponse>> invite(@PathVariable @ValidId String clubId,
                                                                  @Valid @RequestBody InviteMemberRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(invitationService.invite(clubId, request), translator.get("club.invitation.sent.success")));
    }

    @GetMapping("/invitations/received")
    @Operation(summary = "Lời mời tôi nhận", description = "Mặc định PENDING, mới nhất trước; lời mời quá hạn hiển thị EXPIRED.")
    public ApiResponse<PageResponse<InvitationResponse>> received(
            @RequestParam(required = false) InvitationStatus status,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(invitationService.getReceived(status, page, size),
                translator.get("club.invitation.list.success"));
    }

    @GetMapping("/{clubId}/invitations")
    @Operation(summary = "Lời mời của CLB (Collaborator)", description = "Lọc theo trạng thái (tùy chọn), mới nhất trước.")
    public ApiResponse<PageResponse<InvitationResponse>> clubInvitations(
            @PathVariable @ValidId String clubId,
            @RequestParam(required = false) InvitationStatus status,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(invitationService.getClubInvitations(clubId, status, page, size),
                translator.get("club.invitation.list.success"));
    }

    @PatchMapping("/invitations/{invitationId}")
    @Operation(summary = "Chấp nhận / từ chối lời mời",
            description = "Chỉ người được mời. action = ACCEPT: vào CLB, result là thông tin thành viên; DECLINE: result là "
                    + "lời mời sau khi từ chối. Thay POST .../accept và .../decline.")
    public ApiResponse<?> respond(@PathVariable @Positive(message = "{validation.id.positive}") Long invitationId, @Valid @RequestBody RespondRequest request) {
        if (request.getAction() == RespondAction.ACCEPT) {
            return ApiResponse.success(invitationService.accept(invitationId), translator.get("club.invitation.accepted.success"));
        }
        return ApiResponse.success(invitationService.decline(invitationId), translator.get("club.invitation.declined.success"));
    }

    @DeleteMapping("/{clubId}/invitations/{invitationId}")
    @Operation(summary = "Thu hồi lời mời", description = "Người mời, hoặc Collaborator trở lên của CLB.")
    public ApiResponse<InvitationResponse> revoke(@PathVariable @ValidId String clubId, @PathVariable @Positive(message = "{validation.id.positive}") Long invitationId) {
        return ApiResponse.success(invitationService.revoke(clubId, invitationId),
                translator.get("club.invitation.revoked.success"));
    }
}
