package DoAn2026.Common.Media;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.util.StringUtils;

/**
 * Khóa kết nối Cloudinary (app.cloudinary.*). Mỗi service kế thừa lớp này, gắn @ConfigurationProperties và chỉ khai
 * báo thêm thư mục/giới hạn của mình.
 */
@Getter
@Setter
@NoArgsConstructor
public class CloudinaryProperties {

    private String cloudName;
    private String apiKey;
    private String apiSecret;

    public boolean isConfigured() {
        return StringUtils.hasText(cloudName) && StringUtils.hasText(apiKey) && StringUtils.hasText(apiSecret);
    }
}
