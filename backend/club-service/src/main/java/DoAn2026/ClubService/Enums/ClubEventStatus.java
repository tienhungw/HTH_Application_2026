package DoAn2026.ClubService.Enums;

/**
 * EXPIRED: còn chờ duyệt khi đã tới startAt (Leader không duyệt kịp).
 */
public enum ClubEventStatus {
    PENDING_APPROVAL,
    PUBLISHED,
    REJECTED,
    CANCELLED,
    EXPIRED
}
