package DoAn2026.Common.Security;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Utils.Ids;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Service phía sau Gateway tin header X-User-Id / X-User-Role do Gateway gắn sau khi
 * xác thực JWT (Gateway luôn xóa header này nếu client tự gửi lên).
 * Principal là ID của người dùng, authority là ROLE_<role>.
 */
public class HeaderAuthenticationFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String userId = parseUserId(request.getHeader(ApiConstants.HEADER_USER_ID));
        if (userId != null) {
            String role = request.getHeader(ApiConstants.HEADER_USER_ROLE);
            List<SimpleGrantedAuthority> authorities = StringUtils.hasText(role)
                    ? List.of(new SimpleGrantedAuthority(ApiConstants.ROLE_PREFIX + role.trim()))
                    : List.of();
            SecurityContextHolder.getContext()
                    .setAuthentication(new UsernamePasswordAuthenticationToken(userId, null, authorities));
        }
        chain.doFilter(request, response);
    }

    private static String parseUserId(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        try {
            return Ids.normalize(raw);
        } catch (IllegalArgumentException e) {
            // Sai định dạng thì coi như ẩn danh, để Spring Security trả 401 thay vì 500
            return null;
        }
    }
}
