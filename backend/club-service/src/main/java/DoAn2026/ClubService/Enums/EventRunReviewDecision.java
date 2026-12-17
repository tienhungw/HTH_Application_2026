package DoAn2026.ClubService.Enums;

/**
 * Leader/Collaborator xem xét buổi chạy bị gắn cờ trong phạm vi một sự kiện của CLB mình.
 */
public enum EventRunReviewDecision {
    // Chấp nhận: bỏ cờ trong sự kiện này
    ACCEPT,
    // Loại buổi chạy khỏi sự kiện này (không đổi trạng thái toàn hệ thống), tính lại tiến độ
    DISQUALIFY
}
