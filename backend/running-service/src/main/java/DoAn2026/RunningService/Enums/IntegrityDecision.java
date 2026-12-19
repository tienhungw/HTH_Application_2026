package DoAn2026.RunningService.Enums;

/**
 * Kết luận của admin cho buổi chạy bị gắn cờ.
 */
public enum IntegrityDecision {
    // Không gian lận: bỏ cờ ở mọi nơi
    CLEARED,
    // Gian lận: loại khỏi mọi bảng xếp hạng, trừ khỏi tổng quãng đường, không tính thống kê
    CONFIRMED_CHEAT
}
