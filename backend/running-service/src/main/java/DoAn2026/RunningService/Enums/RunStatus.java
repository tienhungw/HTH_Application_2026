package DoAn2026.RunningService.Enums;

public enum RunStatus {
    RUNNING, PAUSED, FINISHED, DISCARDED;

    public boolean isActive() {
        return this == RUNNING || this == PAUSED;
    }
}
