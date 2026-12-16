package DoAn2026.DeviceService.Enums;

/**
 * AVAILABLE: đã đăng ký, chưa ai nhận. PAIRED: đang gắn với đúng một người dùng.
 * DISABLED: admin ngừng sử dụng; không nhận được, không đăng nhập MQTT được.
 */
public enum DeviceLifecycleStatus {
    AVAILABLE,
    PAIRED,
    DISABLED
}
