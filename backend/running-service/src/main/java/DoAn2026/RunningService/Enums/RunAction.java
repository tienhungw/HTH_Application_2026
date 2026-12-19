package DoAn2026.RunningService.Enums;

/**
 * Thao tác trên buổi chạy, dùng để báo lỗi INVALID_RUN_TRANSITION bằng tên đã dịch (running.action.*).
 */
public enum RunAction {
    PAUSE, RESUME, FINISH, DISCARD;

    public String messageKey() {
        return "running.action." + name().toLowerCase();
    }
}
