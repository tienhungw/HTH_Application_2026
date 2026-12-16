package DoAn2026.DeviceService.Enums;

/**
 * Thao tác admin trên trạng thái thiết bị (PATCH /admin/devices/{id}/status).
 */
public enum DeviceStatusAction {
    // Broker ngắt kết nối ngay, thiết bị không đăng nhập lại được, gỡ mọi tài khoản đang ghép. Bắt buộc lý do
    DISABLE,
    // Thiết bị về trạng thái chưa ai nhận, đăng nhập MQTT lại được. Lý do tùy chọn
    ENABLE
}
