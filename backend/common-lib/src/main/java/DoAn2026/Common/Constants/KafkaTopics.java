package DoAn2026.Common.Constants;

/**
 * Tên topic Kafka cho toàn hệ thống (kể cả service làm sau).
 * Mỗi topic có thêm topic lỗi "topic.DLT", được tạo bởi infra/kafka/create-topics.sh.
 */
public final class KafkaTopics {
    private KafkaTopics() {}

    public static final String DLT_SUFFIX = ".DLT";

    public static final String AUTH_USER_REGISTERED = "auth.user-registered";
    public static final String AUTH_ACCOUNT_STATUS_CHANGED = "auth.account-status-changed";
    public static final String AUTH_CONTACT_CHANGED = "auth.contact-changed";
    public static final String AUTH_USER_DELETED = "auth.user-deleted";
    // Tài khoản một phiên vừa đăng nhập ở nơi khác: đóng WebSocket và xóa push token của phiên cũ
    public static final String AUTH_SESSION_REPLACED = "auth.session-replaced";

    public static final String USER_PROFILE_COMPLETED = "user.profile-completed";
    public static final String USER_PROFILE_UPDATED = "user.profile-updated";

    public static final String SOCIAL_FRIEND_REQUEST_SENT = "social.friend-request-sent";
    public static final String SOCIAL_FRIEND_REQUEST_ACCEPTED = "social.friend-request-accepted";

    public static final String CLUB_REQUEST_SUBMITTED = "club.request-submitted";
    public static final String CLUB_REQUEST_REVIEWED = "club.request-reviewed";
    public static final String CLUB_MEMBER_INVITED = "club.member-invited";
    public static final String CLUB_EVENT_SUBMITTED = "club.event-submitted";
    public static final String CLUB_EVENT_PUBLISHED = "club.event-published";
    // Thông báo CLB chưa có topic riêng (yêu cầu tham gia, đổi vai trò...): một topic chung, Social render theo type
    public static final String CLUB_NOTIFICATION_REQUESTED = "club.notification-requested";

    public static final String DEVICE_TELEMETRY_RECEIVED = "device.telemetry-received";
    public static final String DEVICE_STATUS_CHANGED = "device.status-changed";
    // Vị trí thiết bị nhảy không thể đạt được (IMPOSSIBLE_TRAVEL) trong lúc có người dùng: Running gắn cờ buổi chạy
    public static final String DEVICE_LOCATION_ANOMALY = "device.location-anomaly";

    public static final String RUN_COMPLETED = "run.completed";
    public static final String RUN_RATED = "run.rated";
    // Buổi chạy bị nghi gian lận (chỉ gắn cờ, vẫn tính thành tích); club-service báo leader
    public static final String RUN_INTEGRITY_FLAGGED = "run.integrity-flagged";
    // Admin kết luận CLEARED / CONFIRMED_CHEAT: club/user/social cập nhật xếp hạng, tổng quãng đường, thông báo
    public static final String RUN_INTEGRITY_REVIEWED = "run.integrity-reviewed";

    public static final String HEALTH_ALERT_RAISED = "health.alert-raised";
    public static final String SOS_TRIGGERED = "sos.triggered";
}
