package DoAn2026.RunningService.Enums;

/**
 * Lý do gắn cờ nghi gian lận (chỉ là dấu hiệu, không phải kết luận). Ngưỡng ở app.running.integrity.* và
 * app.device.integrity.* (IMPOSSIBLE_TRAVEL do device-service phát hiện).
 */
public enum IntegrityReason {
    // Vị trí nhảy xa với tốc độ không thể đạt được (device.location-anomaly)
    IMPOSSIBLE_TRAVEL,
    // Tốc độ trung bình trượt 60 giây vượt ngưỡng liên tục đủ lâu
    SUSTAINED_HIGH_SPEED,
    // Đi nhanh nhưng nhịp tim thấp bất thường (đi xe)
    SPEED_HEART_RATE_MISMATCH,
    // Nhiều điểm bị loại do nhảy (JUMP) so với số điểm có GPS
    FREQUENT_JUMPS,
    // Nhịp độ trung bình cả buổi nhanh hơn mức thực tế
    UNREALISTIC_PACE
}
