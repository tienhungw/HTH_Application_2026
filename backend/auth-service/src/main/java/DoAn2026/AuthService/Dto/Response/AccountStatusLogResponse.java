package DoAn2026.AuthService.Dto.Response;

import DoAn2026.Common.Enums.AccountStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Một lần chuyển trạng thái tài khoản")
public class AccountStatusLogResponse {

    private Long id;
    private AccountStatus fromStatus;
    private AccountStatus toStatus;
    private String reason;

    @Schema(format = "uuid", description = "Id người thực hiện (admin hoặc chính chủ tài khoản)")
    private String performedBy;

    private LocalDateTime createdAt;
}
