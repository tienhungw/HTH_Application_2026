package DoAn2026.RunningService.Enums;

/**
 * Trạng thái theo dõi nhịp tim của một buổi chạy (Redis running:hr:{runId}).
 */
public enum AlertPhase {
    MONITORING, ALERTING, COOLDOWN, MUTED, SOS_SENT
}
