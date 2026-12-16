package DoAn2026.AuthService.Dto.Response;

import DoAn2026.AuthService.Enums.SocialProvider;
import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.Common.Enums.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Thông tin tài khoản cho admin: thêm các trường vận hành mà người dùng thường không cần thấy.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Thông tin tài khoản dành cho quản trị viên")
public class AdminAccountResponse {

    @Schema(format = "uuid")
    private String id;
    private String email;
    private String phoneNumber;
    private UserRole role;
    private AccountStatus status;
    private boolean profileCompleted;
    private LocalDateTime emailVerifiedAt;
    private LocalDateTime createdAt;

    @Schema(description = "Lần đăng nhập thành công gần nhất")
    private LocalDateTime lastLoginAt;

    @Schema(description = "Thời điểm hết tạm khóa do đăng nhập sai nhiều lần")
    private LocalDateTime loginLockedUntil;

    private int failedLoginCount;

    @Schema(description = "Google/Facebook đã liên kết")
    private List<SocialProvider> linkedProviders;

    @Schema(description = "false: tài khoản tạo từ mạng xã hội chưa đặt mật khẩu")
    private boolean hasPassword;
}
