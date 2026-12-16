package DoAn2026.AuthService.Controller;

import DoAn2026.AuthService.Dto.Request.ChangeEmailRequest;
import DoAn2026.AuthService.Dto.Request.ChangePasswordRequest;
import DoAn2026.AuthService.Dto.Request.ChangePhoneRequest;
import DoAn2026.AuthService.Dto.Request.ConfirmEmailChangeRequest;
import DoAn2026.AuthService.Dto.Request.DeleteAccountRequest;
import DoAn2026.AuthService.Dto.Request.LogoutRequest;
import DoAn2026.AuthService.Dto.Request.SocialLinkRequest;
import DoAn2026.AuthService.Dto.Response.AccountResponse;
import DoAn2026.AuthService.Dto.Response.AuthTokenResponse;
import DoAn2026.AuthService.Dto.Response.OtpSentResponse;
import DoAn2026.AuthService.Enums.SocialProvider;
import DoAn2026.AuthService.Service.AccountService;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiConstants.API_BASE + "/auth")
@RequiredArgsConstructor
@Tag(name = "Tài khoản của tôi", description = "Các thao tác trên tài khoản đang đăng nhập. Cần access token.")
public class AccountController {

    private final AccountService accountService;
    private final MessageTranslator translator;

    @PostMapping("/logout")
    @Operation(summary = "Đăng xuất",
            description = "Vô hiệu hóa access token hiện tại và refresh token của thiết bị này.")
    public ApiResponse<Void> logout(
            @Parameter(hidden = true) @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody LogoutRequest request) {
        accountService.logout(authorization, request);
        return ApiResponse.success(null, translator.get("auth.logout.success"));
    }

    @PostMapping("/social/link")
    @Operation(summary = "Liên kết Google / Facebook",
            description = "Gắn thêm một tài khoản Google/Facebook để đăng nhập. Token như POST /auth/social.")
    public ApiResponse<AccountResponse> linkSocial(@Valid @RequestBody SocialLinkRequest request) {
        return ApiResponse.success(accountService.linkSocial(request), translator.get("auth.social_link.success"));
    }

    @DeleteMapping("/social/{provider}")
    @Operation(summary = "Gỡ liên kết Google / Facebook",
            description = "Từ chối (2032) nếu tài khoản chưa có mật khẩu và đây là cách đăng nhập duy nhất.")
    public ApiResponse<AccountResponse> unlinkSocial(@PathVariable SocialProvider provider) {
        return ApiResponse.success(accountService.unlinkSocial(provider), translator.get("auth.social_unlink.success"));
    }

    @GetMapping("/me")
    @Operation(summary = "Thông tin tài khoản", description = "Email, số điện thoại, vai trò, trạng thái của tài khoản đang đăng nhập.")
    public ApiResponse<AccountResponse> me() {
        return ApiResponse.success(accountService.getCurrentAccount(), translator.get("auth.me.success"));
    }

    @PutMapping("/password")
    @Operation(summary = "Đổi mật khẩu",
            description = "Đăng xuất mọi thiết bị khác và trả về cặp token mới cho thiết bị hiện tại. Tài khoản tạo từ "
                    + "Google/Facebook chưa có mật khẩu (hasPassword = false) đặt mật khẩu lần đầu, bỏ trống currentPassword.")
    public ApiResponse<AuthTokenResponse> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        return ApiResponse.success(accountService.changePassword(request), translator.get("auth.password_change.success"));
    }

    @PutMapping("/phone")
    @Operation(summary = "Đổi số điện thoại",
            description = "Cần nhập mật khẩu hiện tại để xác nhận; tài khoản chưa có mật khẩu gửi socialProvider + socialToken.")
    public ApiResponse<AccountResponse> changePhone(@Valid @RequestBody ChangePhoneRequest request) {
        return ApiResponse.success(accountService.changePhone(request), translator.get("auth.phone_change.success"));
    }

    @PostMapping("/email/change-request")
    @Operation(summary = "Yêu cầu đổi email",
            description = "Cần mật khẩu hiện tại. Gửi OTP tới email mới; email chỉ được đổi sau khi xác nhận OTP.")
    public ApiResponse<OtpSentResponse> requestEmailChange(@Valid @RequestBody ChangeEmailRequest request) {
        return ApiResponse.success(accountService.requestEmailChange(request), translator.get("auth.email_change_request.success"));
    }

    @PostMapping("/email/change-confirm")
    @Operation(summary = "Xác nhận đổi email", description = "Nhập OTP đã gửi tới email mới.")
    public ApiResponse<AccountResponse> confirmEmailChange(@Valid @RequestBody ConfirmEmailChangeRequest request) {
        return ApiResponse.success(accountService.confirmEmailChange(request), translator.get("auth.email_change_confirm.success"));
    }

    @DeleteMapping("/account")
    @Operation(summary = "Xóa tài khoản",
            description = "Cần mật khẩu hiện tại. Tài khoản bị xóa và đăng xuất khỏi mọi thiết bị; email/sdt có thể dùng để đăng ký lại.")
    public ApiResponse<Void> deleteAccount(@Valid @RequestBody DeleteAccountRequest request) {
        accountService.deleteAccount(request);
        return ApiResponse.success(null, translator.get("auth.account_delete.success"));
    }
}
