package DoAn2026.SocialService.Enums;

/**
 * Quan hệ giữa người xem và một người khác, chỉ dùng trong response (không lưu database).
 */
public enum RelationshipStatus {
    NONE,
    FRIEND,
    REQUEST_SENT,
    REQUEST_RECEIVED,
    SELF
}
