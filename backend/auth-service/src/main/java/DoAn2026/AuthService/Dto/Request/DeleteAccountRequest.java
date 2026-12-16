package DoAn2026.AuthService.Dto.Request;

import DoAn2026.AuthService.Enums.SocialProvider;
import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "Xóa tài khoản (cần xác nhận bằng mật khẩu, hoặc token mạng xã hội nếu chưa có mật khẩu)")
public class DeleteAccountRequest {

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

    @Schema(description = "Lý do xóa (tùy chọn)", example = "Không còn sử dụng")
    @Size(max = 500, message = "{validation.size.max}")
    private String reason;
}
