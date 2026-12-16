package DoAn2026.AuthService.Service;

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

/**
 * Các thao tác của người dùng đã đăng nhập trên chính tài khoản của mình.
 */
public interface AccountService {

    void logout(String authorizationHeader, LogoutRequest request);

    AccountResponse getCurrentAccount();

    AuthTokenResponse changePassword(ChangePasswordRequest request);

    AccountResponse changePhone(ChangePhoneRequest request);

    OtpSentResponse requestEmailChange(ChangeEmailRequest request);

    AccountResponse confirmEmailChange(ConfirmEmailChangeRequest request);

    void deleteAccount(DeleteAccountRequest request);

    // Gắn thêm Google/Facebook vào tài khoản đang đăng nhập
    AccountResponse linkSocial(SocialLinkRequest request);

    // Gỡ liên kết; từ chối nếu đây là cách đăng nhập duy nhất (chưa có mật khẩu)
    AccountResponse unlinkSocial(SocialProvider provider);
}
