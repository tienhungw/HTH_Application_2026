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

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Thông tin tài khoản đăng nhập")
public class AccountResponse {

    @Schema(format = "uuid")
    private String id;
    private String email;
    private String phoneNumber;
    private UserRole role;
    private AccountStatus status;

    @Schema(description = "false thì app chuyển sang màn hình nhập hồ sơ lần đầu")
    private boolean profileCompleted;

    private LocalDateTime emailVerifiedAt;
    private LocalDateTime createdAt;

    @Schema(description = "Google/Facebook đã liên kết; dùng cho màn hình cài đặt đăng nhập", example = "[\"GOOGLE\"]")
    private List<SocialProvider> linkedProviders;

    @Schema(description = "false: tài khoản tạo từ Google/Facebook chưa đặt mật khẩu. PUT /auth/password đặt lần đầu "
            + "không cần mật khẩu cũ; đổi email/số điện thoại/xóa tài khoản cần socialProvider + socialToken thay mật khẩu")
    private boolean hasPassword;
}
