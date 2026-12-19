package DoAn2026.RunningService.Service;

import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Enums.FinishReason;
import java.time.LocalDateTime;
import DoAn2026.RunningService.Dto.Request.StartRunRequest;
import DoAn2026.RunningService.Dto.Response.RunSessionResponse;
import DoAn2026.RunningService.Dto.Response.RunSummaryResponse;


/**
 * Buổi chạy đang diễn ra của người dùng hiện tại: bắt đầu, xem, tạm dừng, tiếp tục, kết thúc, hủy.
 */
public interface RunSessionService {

    RunSessionResponse start(String userId, StartRunRequest request);

    RunSessionResponse current(String userId);

    RunSessionResponse pause(String userId);

    RunSessionResponse resume(String userId);

    RunSummaryResponse finish(String userId);

    RunSummaryResponse discard(String userId);

    // ---------- Kết thúc do hệ thống, xóa dữ liệu khi xóa tài khoản ----------

    // Kết thúc buổi chạy: lệnh của người dùng (MANUAL) và hệ thống (tới đích, watchdog, xóa tài khoản). Gọi trong transaction
    RunSummaryResponse finishBySystem(Run run, FinishReason reason, LocalDateTime now);


    // auth.user-deleted: kết thúc buổi đang chạy (không phát run.completed) rồi xóa mọi buổi chạy
    void deleteUserData(String userId);
}
