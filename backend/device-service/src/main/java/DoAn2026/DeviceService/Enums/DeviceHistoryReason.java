package DoAn2026.DeviceService.Enums;

public enum DeviceHistoryReason {
    USER_REQUEST,
    ADMIN_REQUEST,
    ACCOUNT_DELETED,
    // Nhận được bản tin (online, heartbeat hoặc telemetry) khi đang OFFLINE
    MQTT_CONNECTED,
    // Broker phát Last Will khi thiết bị rớt đột ngột, hoặc firmware gửi "offline" khi tắt chủ động
    LAST_WILL,
    // Quá app.device.offline-timeout không nhận bản tin nào
    HEARTBEAT_TIMEOUT,
    // Lúc khởi động database ghi ONLINE nhưng Redis không còn dấu vết
    SERVICE_RESTART,
    // Ghép bị từ chối vì thiết bị đã đủ app.device.max-pairings-per-device tài khoản
    PAIRING_LIMIT,
    // Admin vô hiệu hóa thiết bị: mọi ghép bị gỡ
    DEVICE_DISABLED,
    // Running Service giữ thiết bị khi bắt đầu chạy, trả khi buổi chạy kết thúc
    RUN_STARTED,
    RUN_ENDED,
    // Giữ quá app.device.session-max-idle mà không có bản tin nào: tự trả
    SESSION_IDLE_TIMEOUT,
    // Hai bản tin liên tiếp ở vị trí cách xa vị trí hợp lệ trước đó với tốc độ suy ra không thể đạt được
    IMPOSSIBLE_TRAVEL
}
