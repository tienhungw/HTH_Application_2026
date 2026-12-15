package DoAn2026.Common.Enums;

/**
 * Trạng thái kiểm tra tính trung thực của buổi chạy (Running là nguồn chính).
 * Chỉ CONFIRMED_CHEAT (admin kết luận) mới bị loại khỏi xếp hạng và tổng quãng đường; SUSPECTED vẫn tính như thường.
 */
public enum RunIntegrityStatus {
    CLEAN,
    // Có ít nhất một dấu hiệu nghi ngờ; chờ admin hoặc leader CLB xem xét
    SUSPECTED,
    // Admin xem xét: không gian lận, bỏ cờ
    CLEARED,
    // Admin kết luận gian lận
    CONFIRMED_CHEAT;

    public boolean isCountedInRankings() {
        return this != CONFIRMED_CHEAT;
    }
}
