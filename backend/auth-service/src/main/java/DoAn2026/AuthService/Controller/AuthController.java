package DoAn2026.AuthService.Controller;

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
import DoAn2026.AuthService.Service.AuthService;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiConstants.API_BASE + "/auth")
@RequiredArgsConstructor
@SecurityRequirements
@Tag(name = "Xác thực (công khai)", description = "Đăng ký, đăng nhập, làm mới token và quên mật khẩu. Không cần access token.")
public class AuthController {

    private final AuthService authService;
    private final MessageTranslator translator;

    @PostMapping("/register")
    @Operation(summary = "Đăng ký tài khoản",
            description = "Tạo tài khoản ở trạng thái chờ xác thực và gửi OTP 6 chữ số tới email. OTP hết hạn sau 5 phút.")
    public ResponseEntity<ApiResponse<RegisterResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(authService.register(request), translator.get("auth.register.success")));
    }

    @PostMapping("/register/verify")
    @Operation(summary = "Xác thực email đăng ký",
            description = "Nhập OTP đã gửi qua email. Thành công thì tài khoản được kích hoạt và trả về token để vào app ngay.")
    public ApiResponse<AuthTokenResponse> verifyRegistration(@Valid @RequestBody VerifyRegistrationRequest request) {
        return ApiResponse.success(authService.verifyRegistration(request), translator.get("auth.register_verify.success"));
    }

    @PostMapping("/otp/resend")
    @Operation(summary = "Gửi lại OTP",
            description = "Gửi lại mã cho đăng ký (REGISTER) hoặc quên mật khẩu (RESET_PASSWORD). Mỗi lần gửi cách nhau ít nhất 60 giây.")
    public ApiResponse<OtpSentResponse> resendOtp(@Valid @RequestBody ResendOtpRequest request) {
        return ApiResponse.success(authService.resendOtp(request), translator.get("auth.otp_resend.success"));
    }

    @PostMapping("/login")
    @Operation(summary = "Đăng nhập",
            description = "Đăng nhập bằng email hoặc số điện thoại. Sai mật khẩu 5 lần liên tiếp thì bị tạm khóa đăng nhập 15 phút.")
    public ApiResponse<AuthTokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.success(authService.login(request), translator.get("auth.login.success"));
    }

    @PostMapping("/social")
    @Operation(summary = "Đăng nhập / đăng ký bằng Google hoặc Facebook",
            description = "GOOGLE: token là ID token; FACEBOOK: token là user access token. Backend tự kiểm tra token với "
                    + "nhà cung cấp. Chưa có tài khoản thì tạo luôn (newAccount = true). Email Facebook trùng tài khoản "
                    + "có sẵn: lỗi 2028, đăng nhập bằng mật khẩu rồi liên kết trong cài đặt.")
    public ApiResponse<AuthTokenResponse> socialLogin(@Valid @RequestBody SocialLoginRequest request) {
        return ApiResponse.success(authService.socialLogin(request), translator.get("auth.social_login.success"));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Làm mới token",
            description = "Đổi refresh token lấy cặp token mới. Refresh token cũ mất hiệu lực ngay; dùng lại token cũ sẽ đăng xuất mọi thiết bị.")
    public ApiResponse<AuthTokenResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ApiResponse.success(authService.refresh(request), translator.get("auth.refresh.success"));
    }

    @PostMapping("/password/forgot")
    @Operation(summary = "Quên mật khẩu",
            description = "Gửi OTP đặt lại mật khẩu về email của tài khoản (kể cả khi nhập số điện thoại).")
    public ApiResponse<OtpSentResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return ApiResponse.success(authService.forgotPassword(request), translator.get("auth.password_forgot.success"));
    }

    @PostMapping("/password/forgot/verify")
    @Operation(summary = "Xác thực OTP quên mật khẩu",
            description = "Đúng OTP thì nhận reset token dùng một lần, hiệu lực 10 phút.")
    public ApiResponse<ResetTokenResponse> verifyResetOtp(@Valid @RequestBody VerifyResetOtpRequest request) {
        return ApiResponse.success(authService.verifyResetOtp(request), translator.get("auth.password_forgot_verify.success"));
    }

    @PostMapping("/password/reset")
    @Operation(summary = "Đặt lại mật khẩu",
            description = "Đặt mật khẩu mới bằng reset token. Mọi thiết bị bị đăng xuất, người dùng phải đăng nhập lại.")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ApiResponse.success(null, translator.get("auth.password_reset.success"));
    }
}
