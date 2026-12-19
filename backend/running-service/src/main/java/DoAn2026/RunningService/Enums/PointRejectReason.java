package DoAn2026.RunningService.Enums;

/**
 * Lý do một điểm GPS không được cộng quãng đường. GAP_ANCHOR là ngoại lệ: điểm vẫn được chấp nhận (làm mốc mới)
 * nhưng không nối với điểm trước vì mất tín hiệu quá lâu.
 */
public enum PointRejectReason {
    JUMP, PAUSED, NOISE, GAP_ANCHOR, NO_GPS
}
