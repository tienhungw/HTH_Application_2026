package DoAn2026.ApiGateway.Configuration;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Cấu hình riêng của Gateway (tiền tố app.gateway trong application.yaml).
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.gateway")
public class GatewayAppProperties {

    // Đường dẫn không cần token; thêm mới thì chỉ sửa application.yaml
    private List<PublicPath> publicPaths = new ArrayList<>();

    private List<String> corsAllowedOrigins = new ArrayList<>();

    // Base64 của public key RSA dạng X.509 DER (biến môi trường JWT_PUBLIC_KEY)
    private String jwtPublicKey;

    @Getter
    @Setter
    @NoArgsConstructor
    public static class PublicPath {
        // Để trống nghĩa là mọi method
        private String method;
        // Ant pattern, ví dụ /api/v1/auth/login
        private String path;
    }
}
