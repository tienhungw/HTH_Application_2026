package DoAn2026.RunningService.Service;

import DoAn2026.RunningService.Dto.Request.SosRequest;
import DoAn2026.RunningService.Dto.Response.SosResponse;
import DoAn2026.RunningService.Dto.Response.HeartRateAlertResponse;

import java.time.LocalDateTime;

/**
 * An toàn khi chạy: cảnh báo nhịp tim, SOS tự động khi bỏ lỡ cảnh báo liên tiếp, SOS bấm tay.
 *
 * Cảnh báo nhịp tim cao. Backend quyết định khi nào cảnh báo, đếm giờ, đếm lần bỏ lỡ và gửi SOS;
 * app chỉ rung máy, hiện nút "Tắt" và gọi acknowledge.
 *
 * MONITORING → (vượt ngưỡng liên tục ≥ sustain) → ALERTING → (bấm Tắt) → MUTED 2 phút, misses = 0
 *                                                         → (quá hạn) → misses + 1 → COOLDOWN 1 phút | SOS_SENT
 */
public interface RunSafetyService {

    // Mỗi mẫu nhịp tim của buổi RUNNING hoặc PAUSED, gọi sau commit của bản tin (transaction riêng)
    void onSample(String runId, int bpm, LocalDateTime recordedAt);

    HeartRateAlertResponse acknowledge(String userId, String alertId);

    // Job: cảnh báo đã quá hạn bấm "Tắt" (deadline + ack-grace)
    void handleExpired(String runId);

    // Trong transaction kết thúc/hủy buổi chạy: đóng cảnh báo đang mở (RUN_ENDED), xóa trạng thái sau commit
    void onRunEnded(String runId, LocalDateTime now);

    // Đọc trạng thái hiện tại để hiển thị (không dựng lại); null nếu chưa có
    HeartRateState currentState(String runId);

    // SOS bấm tay (đang chạy: vị trí thiết bị; không chạy: vị trí điện thoại). SOS tự động khi bỏ lỡ cảnh báo nhịp tim
    // liên tiếp nằm trong luồng hết hạn cảnh báo (handleExpired)
    SosResponse triggerSos(String userId, SosRequest request);
}
