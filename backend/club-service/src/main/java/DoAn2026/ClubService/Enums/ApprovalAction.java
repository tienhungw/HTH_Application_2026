package DoAn2026.ClubService.Enums;

/**
 * Duyệt hoặc từ chối: yêu cầu tạo CLB (admin), yêu cầu tham gia CLB, sự kiện chờ duyệt.
 */
public enum ApprovalAction {
    APPROVE,
    // Bắt buộc lý do 5-500 ký tự (gửi kèm thông báo)
    REJECT
}
