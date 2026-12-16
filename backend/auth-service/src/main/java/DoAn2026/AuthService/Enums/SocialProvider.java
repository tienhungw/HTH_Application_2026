package DoAn2026.AuthService.Enums;

/**
 * Nhà cung cấp đăng nhập mạng xã hội. Tên lưu ở account_identities.provider và LoginMethod cùng tên.
 */
public enum SocialProvider {
    GOOGLE,
    FACEBOOK;

    public LoginMethod loginMethod() {
        return LoginMethod.valueOf(name());
    }
}
