package DoAn2026.AuthService.Dto.Response;

import DoAn2026.AuthService.Enums.LoginMethod;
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
@Schema(description = "Một lần đăng nhập (mở phiên mới)")
public class LoginHistoryResponse {

    @Schema(description = "Mã phiên (claim sid trong JWT)")
    private String sessionId;
    private LoginMethod method;
    private String ipAddress;
    private String userAgent;
    private LocalDateTime loggedInAt;
    @Schema(description = "true nếu đây là phiên đang hiện hành (chỉ có với tài khoản một phiên)")
    private boolean current;
}
