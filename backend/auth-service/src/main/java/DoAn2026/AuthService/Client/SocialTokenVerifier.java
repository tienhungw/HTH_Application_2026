package DoAn2026.AuthService.Client;

import DoAn2026.AuthService.Enums.SocialProvider;

/**
 * Kiểm tra token do app lấy từ SDK của nhà cung cấp. Backend tự hỏi nhà cung cấp, không tin thông tin app gửi kèm.
 * Hai cài đặt: GoogleTokenVerifier (ID token), FacebookTokenVerifier (user access token).
 */
public interface SocialTokenVerifier {

    SocialProvider provider();

    // false khi chưa cấu hình khóa: API trả SOCIAL_PROVIDER_DISABLED
    boolean isEnabled();

    /**
     * @throws DoAn2026.Common.Exception.AppException SOCIAL_TOKEN_INVALID (token sai, hết hạn, cấp cho app khác) hoặc
     *                                                SOCIAL_PROVIDER_UNAVAILABLE (không gọi được nhà cung cấp)
     */
    SocialProfile verify(String token);
}
