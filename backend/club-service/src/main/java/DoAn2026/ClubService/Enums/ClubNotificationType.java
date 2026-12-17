package DoAn2026.ClubService.Enums;

/**
 * Loại thông báo phát qua club.notification-requested; Social render theo tên hằng. EVENT_*: params có eventName (EVENT_REJECTED, EVENT_CANCELLED có thêm reason). Bảng tham số đầy đủ: README mục "Thông báo".
 */
public enum ClubNotificationType {
    JOIN_REQUEST_SUBMITTED,
    JOIN_REQUEST_APPROVED,
    JOIN_REQUEST_REJECTED,
    ROLE_CHANGED,
    MEMBER_REMOVED,
    LEADERSHIP_TRANSFERRED,
    CLUB_DELETED,
    EVENT_REJECTED,
    EVENT_CANCELLED,
    EVENT_APPROVED,
    // Sự kiện đã đăng bị tạm dừng / được tiếp tục: báo người tham gia (params: eventName)
    EVENT_PAUSED,
    EVENT_RESUMED,
    NEW_POST,
    CLUB_SUSPENDED,
    CLUB_REACTIVATED,
    // Buổi chạy trong sự kiện bị gắn cờ nghi gian lận: báo Leader/Collaborator
    EVENT_RUN_FLAGGED,
    // Leader/Collaborator loại buổi chạy khỏi sự kiện: báo người chạy
    EVENT_RUN_DISQUALIFIED
}
