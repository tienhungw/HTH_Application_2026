package DoAn2026.Common.Security;

import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Exception.CommonErrorCode;
import DoAn2026.Common.Utils.Ids;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;


/**
 * Lấy người dùng hiện tại (do HeaderAuthenticationFilter đặt vào SecurityContext).
 */
public final class SecurityUtils {
    private SecurityUtils() {}

    public static String getCurrentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        // Principal ẩn danh của Spring cũng là String ("anonymousUser"): chỉ nhận chuỗi có dạng ID
        if (auth != null && auth.getPrincipal() instanceof String userId && Ids.isValid(userId)) {
            return userId;
        }
        throw new AppException(CommonErrorCode.UNAUTHENTICATED);
    }
}
