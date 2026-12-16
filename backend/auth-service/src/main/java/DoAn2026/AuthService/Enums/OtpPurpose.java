package DoAn2026.AuthService.Enums;

/**
 * Mục đích của mã OTP. Mỗi mục đích có key Redis riêng nên OTP đăng ký không dùng được để đặt lại mật khẩu.
 */
public enum OtpPurpose {
    REGISTER,
    RESET_PASSWORD,
    CHANGE_EMAIL
}
