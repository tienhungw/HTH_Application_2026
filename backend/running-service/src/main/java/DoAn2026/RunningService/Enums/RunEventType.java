package DoAn2026.RunningService.Enums;

/**
 * Loại sự kiện đẩy qua /user/queue/run-events.
 */
public enum RunEventType {
    STATUS_CHANGED, RUN_FINISHED, DEVICE_DISCONNECTED, DEVICE_RECONNECTED,
    HEART_RATE_ALERT_STARTED, HEART_RATE_ALERT_ENDED, SOS_SENT,
    // Dấu hiệu nghi gian lận (tốc độ cao bất thường...): data = reason, speedKmh, at, message. Tối đa 1 lần/5 phút/lý do
    INTEGRITY_WARNING
}
