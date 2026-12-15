package DoAn2026.Common.Security;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Exception.CommonErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Bảo vệ API nội bộ /internal/** (service gọi service). Header X-Internal-Token phải
 * khớp app.internal-token. Gateway không bao giờ cho /internal/ đi ra ngoài.
 */
public class InternalTokenFilter extends OncePerRequestFilter {

    private final byte[] expectedToken;
    private final JsonErrorWriter errorWriter;

    public InternalTokenFilter(String internalToken, JsonErrorWriter errorWriter) {
        this.expectedToken = internalToken == null ? new byte[0] : internalToken.getBytes(StandardCharsets.UTF_8);
        this.errorWriter = errorWriter;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(ApiConstants.INTERNAL_BASE + "/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String provided = request.getHeader(ApiConstants.HEADER_INTERNAL_TOKEN);
        // So sánh thời gian hằng để không lộ token qua thời gian phản hồi
        boolean valid = provided != null
                && expectedToken.length > 0
                && MessageDigest.isEqual(expectedToken, provided.getBytes(StandardCharsets.UTF_8));
        if (!valid) {
            errorWriter.write(request, response, CommonErrorCode.INVALID_INTERNAL_TOKEN);
            return;
        }
        chain.doFilter(request, response);
    }
}
