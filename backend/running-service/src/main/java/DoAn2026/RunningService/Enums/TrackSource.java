package DoAn2026.RunningService.Enums;

/**
 * Nguồn điểm GPS dùng lúc kết thúc buổi chạy: FULL = đủ điểm trong bộ đệm Redis (running:points:{runId});
 * KEYFRAMES = bộ đệm thiếu (Redis mất / khởi động lại) nên chỉ có điểm mốc trong database, kết quả thô hơn.
 */
public enum TrackSource {
    FULL, KEYFRAMES
}
