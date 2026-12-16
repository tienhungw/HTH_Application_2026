package DoAn2026.UserService.Configuration;

import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Các nhóm cấu hình của User trong application.yaml (app.cloudinary, app.emergency-contact).
 * Đăng ký bean ở UserConfig.
 */
public final class UserProperties {
    private UserProperties() {}

    /**
     * Không bắt buộc: thiếu cấu hình thì service vẫn chạy (để thành viên chưa có tài khoản Cloudinary
     * vẫn làm việc được), chỉ các API avatar trả lỗi.
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @ConfigurationProperties(prefix = "app.cloudinary")
    public static class CloudinaryProperties extends DoAn2026.Common.Media.CloudinaryProperties {
        private String avatarFolderPrefix = "doan2026/avatars";
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @Validated
    @ConfigurationProperties(prefix = "app.emergency-contact")
    public static class EmergencyContactProperties {

        // Số liên hệ khẩn cấp tối đa của một người
        @Min(1)
        private int max = 5;
    }
}
