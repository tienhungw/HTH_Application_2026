package DoAn2026.AuthService.Dto.Request;

import DoAn2026.AuthService.Enums.SocialProvider;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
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
@Schema(description = "Yêu cầu đổi email; OTP được gửi tới email mới")
public class ChangeEmailRequest {

    @Schema(description = "Email mới", example = "email.moi@gmail.com")
    @NotBlank(message = "{validation.required}")
    @Email(message = "{validation.email.invalid}")
    @Size(max = 255, message = "{validation.size.max}")
    private String newEmail;

    // Bắt buộc với tài khoản có mật khẩu (service kiểm tra, trả lỗi validation ở trường password như trước)
    @Schema(description = "Mật khẩu hiện tại. Tài khoản tạo từ Google/Facebook chưa có mật khẩu (hasPassword = false) "
            + "thì gửi socialProvider + socialToken thay thế", example = "Password123")
    @Size(max = 64, message = "{validation.size.max}")
    private String password;

    @Schema(description = "Chỉ dùng khi tài khoản chưa có mật khẩu: nhà cung cấp đã liên kết", example = "GOOGLE")
    private SocialProvider socialProvider;

    @Schema(description = "Chỉ dùng khi tài khoản chưa có mật khẩu: token MỚI lấy từ SDK của nhà cung cấp đó "
            + "(Google: ID token, Facebook: access token), để xác nhận đúng chủ tài khoản")
    @Size(max = 4096, message = "{validation.size.max}")
    private String socialToken;
}
