package DoAn2026.DeviceService.Enums;

public enum DeviceHistoryEventType {
    PAIRED,
    UNPAIRED,
    ONLINE,
    OFFLINE,
    DISABLED,
    ENABLED,
    // Tài khoản thứ (max + 1) nhập đúng mã nhưng thiết bị đã đủ số tài khoản ghép: dấu hiệu dùng chung thiết bị
    PAIRING_REJECTED_LIMIT,
    // Phiên sử dụng (giữ thiết bị cho một buổi chạy) bắt đầu / kết thúc
    SESSION_STARTED,
    SESSION_ENDED,
    // Vị trí nhảy bất thường (IMPOSSIBLE_TRAVEL), kể cả ngoài buổi chạy
    LOCATION_ANOMALY
}
