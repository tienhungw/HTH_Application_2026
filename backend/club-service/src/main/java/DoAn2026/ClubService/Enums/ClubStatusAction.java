package DoAn2026.ClubService.Enums;

/**
 * Admin đổi trạng thái CLB (PATCH /admin/clubs/{clubId}/status).
 */
public enum ClubStatusAction {
    // ACTIVE -> SUSPENDED, bắt buộc lý do (gửi cho thành viên)
    SUSPEND,
    // SUSPENDED -> ACTIVE, lý do tùy chọn (không lưu)
    REACTIVATE
}
