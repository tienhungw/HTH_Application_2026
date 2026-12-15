package DoAn2026.Common.Security;

/**
 * Kết quả kiểm tra một access token còn dùng được không. Gateway (reactive) và BlockingTokenRevocationChecker
 * (khung CONNECT của STOMP) cùng đọc 3 khóa Redis bằng một lệnh MGET rồi gọi {@link #evaluate} để áp đúng một luật:
 * <ol>
 *   <li>auth:bl:{jti} tồn tại -> REVOKED (đăng xuất).</li>
 *   <li>auth:revoked-before:{userId} và iat nhỏ hơn hẳn mốc (giây) -> REVOKED (đổi mật khẩu, khóa, xóa tài khoản).</li>
 *   <li>auth:active-session:{userId} có giá trị, token có sid và sid khác -> SESSION_REPLACED (đăng nhập nơi khác).</li>
 * </ol>
 * Luật sid so sánh chuỗi, không theo thời gian, nên token của phiên mới cấp cùng giây với lần đăng nhập
 * không bị chặn nhầm (khác cách revoked-before). Token không có sid (cấp trước khi nâng cấp) bỏ qua luật 3.
 * Không có khóa active-session (role nhiều phiên như ADMIN, hoặc khóa đã hết hạn) cũng bỏ qua luật 3.
 */
public enum TokenStatus {
    VALID,
    REVOKED,
    SESSION_REPLACED;

    public static TokenStatus evaluate(String blacklisted, String revokedBefore, String activeSession,
                                       String tokenSessionId, long issuedAtEpochSeconds) {
        if (blacklisted != null) {
            return REVOKED;
        }
        if (revokedBefore != null && issuedAtEpochSeconds < parseEpoch(revokedBefore)) {
            return REVOKED;
        }
        if (activeSession != null && tokenSessionId != null && !activeSession.equals(tokenSessionId)) {
            return SESSION_REPLACED;
        }
        return VALID;
    }

    private static long parseEpoch(String raw) {
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            return Long.MIN_VALUE;
        }
    }
}
