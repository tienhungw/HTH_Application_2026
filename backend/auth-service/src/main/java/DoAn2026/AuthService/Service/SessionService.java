package DoAn2026.AuthService.Service;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.AuthService.Configuration.AuthProperties.SessionProperties;
import DoAn2026.AuthService.Dto.Response.AuthTokenResponse;
import DoAn2026.AuthService.Entity.Account;
import DoAn2026.AuthService.Entity.LoginHistory;
import DoAn2026.AuthService.Enums.LoginMethod;
import DoAn2026.AuthService.Event.AuthEventPublisher;
import DoAn2026.AuthService.Repository.LoginHistoryRepository;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Exception.SessionErrorCode;
import DoAn2026.Common.Utils.Ids;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;

/**
 * Phiên đăng nhập (sid). Tài khoản có role trong app.session.single-session-roles (mặc định USER) chỉ có một phiên:
 * mở phiên mới thì mọi refresh token cũ bị xóa, sid hiện hành đổi sang phiên mới (Gateway từ chối access token cũ
 * với SESSION_REPLACED ngay lập tức) và phát auth.session-replaced để running/social đóng WebSocket, social xóa
 * push token của phiên cũ. Role khác (ADMIN) mở được nhiều phiên.
 *
 * Không dùng mốc revoked-before (theo giây) để chặn phiên cũ: token mới cấp cùng giây sẽ không phân biệt được.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionService {

    private static final int MAX_IP_LENGTH = 64;
    private static final int MAX_USER_AGENT_LENGTH = 512;

    private final TokenService tokenService;
    private final SessionProperties properties;
    private final LoginHistoryRepository loginHistoryRepository;
    private final AuthEventPublisher eventPublisher;

    /**
     * Mở phiên mới (đăng nhập, xác thực đăng ký, đổi mật khẩu): người đăng nhập sau được ưu tiên.
     * Phải chạy trong transaction để event và lịch sử chỉ ghi khi commit.
     */
    public AuthTokenResponse startSession(Account account, LoginMethod method) {
        String sid = newSessionId();
        LocalDateTime now = TimeUtils.now();
        if (isSingleSession(account)) {
            // Thu hồi TRƯỚC khi cấp token mới, nếu không refresh token mới cũng bị xóa
            tokenService.revokeRefreshTokens(account.getId());
            String previous = tokenService.swapActiveSession(account.getId(), sid);
            eventPublisher.publishSessionReplaced(account.getId(), sid, previous, now);
        }
        record(account.getId(), sid, method, now);
        return tokenService.issueTokens(account, sid);
    }

    /**
     * Gọi TRƯỚC khi tiêu refresh token: token của phiên đã bị thay thì báo SESSION_REPLACED, không coi là dùng lại
     * refresh token (nếu coi là dùng lại thì sẽ thu hồi luôn phiên mới).
     */
    public void ensureCurrent(TokenService.TokenClaims claims) {
        if (claims.getSessionId() == null || !properties.isSingleSession(claims.getRole())) {
            return;
        }
        String active = tokenService.activeSession(claims.getSubject());
        if (active != null && !active.equals(claims.getSessionId())) {
            throw new AppException(SessionErrorCode.SESSION_REPLACED);
        }
    }

    /**
     * Làm mới token: giữ nguyên sid. Refresh token cũ chưa có sid thì chuyển sang một phiên mới (không xóa refresh
     * token khác: thiết bị khác còn token cũ sẽ tự chuyển ở lần làm mới của nó, phiên làm mới sau được ưu tiên).
     */
    public AuthTokenResponse continueSession(Account account, TokenService.TokenClaims refreshClaims) {
        String sid = refreshClaims.getSessionId();
        if (sid == null) {
            sid = newSessionId();
            LocalDateTime now = TimeUtils.now();
            if (isSingleSession(account)) {
                String previous = tokenService.swapActiveSession(account.getId(), sid);
                eventPublisher.publishSessionReplaced(account.getId(), sid, previous, now);
            }
            record(account.getId(), sid, LoginMethod.REFRESH_MIGRATED, now);
        } else if (isSingleSession(account)) {
            tokenService.keepActiveSession(account.getId(), sid);
        }
        return tokenService.issueTokens(account, sid);
    }

    public boolean isSingleSession(Account account) {
        return account.getRole() != null && properties.isSingleSession(account.getRole().name());
    }

    private void record(String accountId, String sid, LoginMethod method, LocalDateTime now) {
        HttpServletRequest request = currentRequest();
        loginHistoryRepository.save(LoginHistory.builder()
                .accountId(accountId)
                .sessionId(sid)
                .method(method)
                .ipAddress(request == null ? null : truncate(clientIp(request), MAX_IP_LENGTH))
                .userAgent(request == null ? null : truncate(request.getHeader("User-Agent"), MAX_USER_AGENT_LENGTH))
                .loggedInAt(now)
                .build());
    }

    private static String newSessionId() {
        return Ids.newId();
    }

    private static HttpServletRequest currentRequest() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        return attributes instanceof ServletRequestAttributes servlet ? servlet.getRequest() : null;
    }

    // Nginx đặt X-Forwarded-For/X-Real-IP; Gateway nối thêm IP của Nginx vào cuối X-Forwarded-For
    static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        return StringUtils.hasText(realIp) ? realIp.trim() : request.getRemoteAddr();
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
