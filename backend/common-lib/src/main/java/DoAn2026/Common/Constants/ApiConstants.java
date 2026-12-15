package DoAn2026.Common.Constants;

import java.time.ZoneId;

/**
 * Hằng số dùng chung: đường dẫn, header, quy ước JWT và role.
 * JWT: sub = userId (ID dạng chuỗi), jti = ID ngẫu nhiên, iss = doan2026-auth.
 */
public final class ApiConstants {
    private ApiConstants() {}

    public static final String API_BASE = "/api/v1";
    public static final String ADMIN_BASE = "/api/v1/admin";
    public static final String INTERNAL_BASE = "/internal";

    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USER_ROLE = "X-User-Role";
    public static final String HEADER_CORRELATION_ID = "X-Correlation-Id";
    public static final String HEADER_INTERNAL_TOKEN = "X-Internal-Token";
    public static final String HEADER_AUTHORIZATION = "Authorization";
    public static final String BEARER_PREFIX = "Bearer ";

    // Key MDC chứa correlation id, dùng trong log và EventEnvelope
    public static final String MDC_CORRELATION_ID = "correlationId";

    public static final String JWT_ISSUER = "doan2026-auth";
    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_TOKEN_TYPE = "typ";
    // Mã phiên đăng nhập (session id). Mọi token của một lần đăng nhập mang cùng sid; refresh giữ nguyên sid.
    // Token cấp trước khi có claim này không có sid và vẫn hợp lệ tới khi hết hạn
    public static final String CLAIM_SESSION_ID = "sid";
    public static final String TOKEN_TYPE_ACCESS = "access";
    public static final String TOKEN_TYPE_REFRESH = "refresh";

    public static final String ROLE_PREFIX = "ROLE_";
    public static final String ROLE_USER = "USER";
    public static final String ROLE_ADMIN = "ADMIN";

    // Server có thể chạy UTC; tuổi, thống kê theo tháng... tính theo giờ Việt Nam
    public static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
}
