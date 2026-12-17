package DoAn2026.ClubService.Enums;

/**
 * Quan hệ của người đang xem với một CLB; chỉ dùng trong response, không lưu database.
 */
public enum MembershipStatus {
    NONE,
    MEMBER,
    JOIN_REQUESTED,
    INVITED
}
