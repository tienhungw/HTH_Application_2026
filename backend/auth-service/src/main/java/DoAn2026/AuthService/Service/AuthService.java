package DoAn2026.AuthService.Service;

import DoAn2026.AuthService.Dto.Request.ForgotPasswordRequest;
import DoAn2026.AuthService.Dto.Request.LoginRequest;
import DoAn2026.AuthService.Dto.Request.RefreshTokenRequest;
import DoAn2026.AuthService.Dto.Request.RegisterRequest;
import DoAn2026.AuthService.Dto.Request.ResendOtpRequest;
import DoAn2026.AuthService.Dto.Request.ResetPasswordRequest;
import DoAn2026.AuthService.Dto.Request.SocialLoginRequest;
import DoAn2026.AuthService.Dto.Request.VerifyRegistrationRequest;
import DoAn2026.AuthService.Dto.Request.VerifyResetOtpRequest;
import DoAn2026.AuthService.Dto.Response.AuthTokenResponse;
import DoAn2026.AuthService.Dto.Response.OtpSentResponse;
import DoAn2026.AuthService.Dto.Response.RegisterResponse;
import DoAn2026.AuthService.Dto.Response.ResetTokenResponse;

/**
 * Các luồng công khai (chưa đăng nhập): đăng ký, đăng nhập, làm mới token, quên mật khẩu.
 */
public interface AuthService {

    RegisterResponse register(RegisterRequest request);

    AuthTokenResponse verifyRegistration(VerifyRegistrationRequest request);

    OtpSentResponse resendOtp(ResendOtpRequest request);

    AuthTokenResponse login(LoginRequest request);

    AuthTokenResponse refresh(RefreshTokenRequest request);

    OtpSentResponse forgotPassword(ForgotPasswordRequest request);

    ResetTokenResponse verifyResetOtp(VerifyResetOtpRequest request);

    void resetPassword(ResetPasswordRequest request);

    /**
     * Đăng nhập bằng Google/Facebook; chưa có tài khoản thì tạo luôn (newAccount = true). Quy tắc liên kết theo email:
     * backend/auth-service/README.md.
     */
    AuthTokenResponse socialLogin(SocialLoginRequest request);
}
