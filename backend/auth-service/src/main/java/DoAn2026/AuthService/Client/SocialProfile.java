package DoAn2026.AuthService.Client;

import DoAn2026.AuthService.Enums.SocialProvider;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Thông tin người dùng đã được backend tự kiểm tra với nhà cung cấp (không lấy từ app).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SocialProfile {

    private SocialProvider provider;
    // Google: sub; Facebook: id theo app
    private String providerUserId;
    // Có thể null (người dùng không cấp quyền email)
    private String email;
    // Nhà cung cấp xác nhận email đã được xác minh (Google: email_verified; Facebook không cung cấp nên luôn false)
    private boolean emailVerified;
    /**
     * Nhà cung cấp có thẩm quyền với email này (Google: email_verified và là @gmail.com hoặc có hd; xem tài liệu
     * "Verify the Google ID token"). Chỉ khi true mới được tự liên kết với tài khoản sẵn có cùng email.
     */
    private boolean emailAuthoritative;
    private String name;
    private String pictureUrl;
}
