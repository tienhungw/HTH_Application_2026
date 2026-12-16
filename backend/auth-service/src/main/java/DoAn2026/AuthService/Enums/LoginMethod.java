package DoAn2026.AuthService.Enums;

/**
 * Luồng tạo phiên đăng nhập mới (ghi vào login_history).
 */
public enum LoginMethod {
    LOGIN,
    // Xác thực OTP đăng ký xong thì vào app ngay
    REGISTRATION_VERIFIED,
    // Đổi mật khẩu: thiết bị đang đổi nhận phiên mới
    PASSWORD_CHANGED,
    // Refresh token cấp trước khi có claim sid: chuyển sang một phiên có sid ở lần làm mới đầu tiên
    REFRESH_MIGRATED,
    // Đăng nhập (hoặc đăng ký lần đầu) bằng mạng xã hội
    GOOGLE,
    FACEBOOK
}
