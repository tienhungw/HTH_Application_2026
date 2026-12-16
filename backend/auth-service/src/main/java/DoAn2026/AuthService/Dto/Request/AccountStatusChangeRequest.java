package DoAn2026.AuthService.Dto.Request;

import DoAn2026.AuthService.Enums.AccountStatusAction;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Khóa hoặc mở khóa tài khoản, kèm lý do (bắt buộc để lưu vết)")
public class AccountStatusChangeRequest {

    @Schema(description = "LOCK: khóa và đăng xuất mọi thiết bị; UNLOCK: mở khóa", example = "LOCK")
    @NotNull(message = "{validation.not_null}")
    private AccountStatusAction action;

    @Schema(description = "Lý do", example = "Vi phạm điều khoản sử dụng")
    @NotBlank(message = "{validation.required}")
    @Size(min = 5, max = 500, message = "{validation.size}")
    private String reason;
}
