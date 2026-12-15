package DoAn2026.Common.Constants;

/**
 * Cả hệ thống dùng chung một Redis. Mỗi service chỉ ghi vào vùng key có tiền tố của mình.
 */
public final class RedisKeys {
    private RedisKeys() {}

    public static final String AUTH_PREFIX = "auth:";
    public static final String GATEWAY_PREFIX = "gateway:";
    // Để sẵn cho các service làm sau
    public static final String USER_PREFIX = "user:";
    public static final String SOCIAL_PREFIX = "social:";
    public static final String CLUB_PREFIX = "club:";
    public static final String DEVICE_PREFIX = "device:";
    public static final String RUNNING_PREFIX = "running:";
    public static final String ROUTE_PREFIX = "route:";

    public static String authOtp(String purpose, Object accountId) {
        return AUTH_PREFIX + "otp:" + purpose + ":" + accountId;
    }

    public static String authOtpCooldown(String purpose, Object accountId) {
        return AUTH_PREFIX + "otp-cooldown:" + purpose + ":" + accountId;
    }

    public static String authRefreshToken(String jti) {
        return AUTH_PREFIX + "rt:" + jti;
    }

    public static String authUserRefreshTokens(Object accountId) {
        return AUTH_PREFIX + "rt-user:" + accountId;
    }

    // Auth ghi, Gateway đọc: token bị thu hồi theo jti
    public static String authBlacklist(String jti) {
        return AUTH_PREFIX + "bl:" + jti;
    }

    // Auth ghi, Gateway đọc: mọi token có iat nhỏ hơn giá trị này (epoch giây) đều bị từ chối
    public static String authRevokedBefore(Object accountId) {
        return AUTH_PREFIX + "revoked-before:" + accountId;
    }

    // Auth ghi, Gateway và các service có WebSocket đọc: sid đang hiện hành của tài khoản (chỉ role một phiên,
    // app.session.single-session-roles). Token mang sid khác bị từ chối với SESSION_REPLACED. TTL = hạn refresh token
    public static String authActiveSession(Object accountId) {
        return AUTH_PREFIX + "active-session:" + accountId;
    }

    public static String authResetToken(String token) {
        return AUTH_PREFIX + "reset:" + token;
    }

    public static String authPendingEmail(Object accountId) {
        return AUTH_PREFIX + "pending-email:" + accountId;
    }

    public static String gatewayRateLimit(String subject) {
        return GATEWAY_PREFIX + "rate:" + subject;
    }

    // Sorted set: member = deviceId, score = epoch millis lần cuối nhận tin; chỉ chứa thiết bị đang ONLINE
    public static String deviceOnlineSet() {
        return DEVICE_PREFIX + "online";
    }

    // JSON: deviceCode -> deviceId, lifecycleStatus, activeUserId, activeRunId (tránh truy vấn database mỗi bản tin).
    // "v2": định dạng có phiên sử dụng; bản cũ (ownerUserId) không đọc lại sau khi nâng cấp, tự hết hạn theo TTL
    public static String deviceBinding(String deviceCode) {
        return DEVICE_PREFIX + "binding:v2:" + deviceCode;
    }

    // JSON bản tin cảm biến gần nhất, có TTL
    public static String deviceLatestTelemetry(Object deviceId) {
        return DEVICE_PREFIX + "latest:" + deviceId;
    }

    // JSON vị trí GPS hợp lệ gần nhất của thiết bị {lat, lng, at} (luật IMPOSSIBLE_TRAVEL; bản sao trong database)
    public static String deviceLastFix(Object deviceId) {
        return DEVICE_PREFIX + "last-fix:" + deviceId;
    }

    // JSON vị trí "mới" đang chờ bản tin thứ hai xác nhận (một điểm GPS lỗi nhảy xa rồi quay lại thì bỏ), có TTL
    public static String deviceTravelCandidate(Object deviceId) {
        return DEVICE_PREFIX + "travel-candidate:" + deviceId;
    }

    // SET NX có TTL: giới hạn tần suất ghi vị trí hợp lệ gần nhất xuống database
    public static String deviceLastFixPersisted(Object deviceId) {
        return DEVICE_PREFIX + "last-fix-db:" + deviceId;
    }

    // Đếm số lần ghép nối sai của một người dùng, có TTL
    public static String devicePairFailures(Object userId) {
        return DEVICE_PREFIX + "pair-fail:" + userId;
    }

    // runId buổi chạy đang diễn ra của một người (tra nhanh; nguồn chính là database)
    public static String runningActive(Object userId) {
        return RUNNING_PREFIX + "active:" + userId;
    }

    // Hash trạng thái đang chạy: điểm mốc, đoạn, nhịp tim hiện tại, thiết bị còn kết nối
    public static String runningLive(Object runId) {
        return RUNNING_PREFIX + "live:" + runId;
    }

    // List các điểm được chấp nhận gần nhất để tính nhịp độ hiện tại
    public static String runningWindow(Object runId) {
        return RUNNING_PREFIX + "window:" + runId;
    }

    // Đánh dấu vừa đẩy bản cập nhật realtime (SET NX PX): giới hạn tần suất đẩy
    public static String runningLastPush(Object runId) {
        return RUNNING_PREFIX + "last-push:" + runId;
    }

    // JSON trạng thái phát hiện gian lận của buổi chạy: cửa sổ 60 giây (tốc độ, nhịp tim), cờ đang mở, lần cảnh báo cuối
    public static String runningIntegrity(Object runId) {
        return RUNNING_PREFIX + "integrity:" + runId;
    }

    // Hash trạng thái cảnh báo nhịp tim của một buổi chạy (phase, overSince, misses, ...)
    public static String runningHeartRate(Object runId) {
        return RUNNING_PREFIX + "hr:" + runId;
    }

    // Sorted set: member = runId, score = hạn (epoch millis) của cảnh báo nhịp tim đang mở
    public static String runningAlertDeadlines() {
        return RUNNING_PREFIX + "hr-deadlines";
    }

    // List mọi điểm GPS của buổi đang chạy (mỗi phần tử một chuỗi gọn), database chỉ lưu điểm mốc
    public static String runningPoints(Object runId) {
        return RUNNING_PREFIX + "points:" + runId;
    }

    // Khóa SET NX PX: chỉ một instance chạy job dọn điểm GPS chi tiết mỗi đêm
    public static String runningTrackRetentionLock() {
        return RUNNING_PREFIX + "track-retention-lock";
    }

    // Chống bấm SOS trùng: giá trị là sosId đã gửi, có TTL
    public static String runningSosLock(Object userId) {
        return RUNNING_PREFIX + "sos-lock:" + userId;
    }

    // Đếm số phản hồi/báo cáo một người gửi trong một ngày (theo giờ Việt Nam), có TTL
    public static String socialReportDailyCount(Object userId, java.time.LocalDate date) {
        return SOCIAL_PREFIX + "report-count:" + userId + ":" + date;
    }
}
