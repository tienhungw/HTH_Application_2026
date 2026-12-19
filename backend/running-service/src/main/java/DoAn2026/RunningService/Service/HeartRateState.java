package DoAn2026.RunningService.Service;

import DoAn2026.RunningService.Enums.AlertPhase;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


/**
 * Trạng thái theo dõi nhịp tim của một buổi chạy (Redis running:hr:{runId}). Thời điểm lưu dạng epoch millis.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HeartRateState {

    private String runId;
    @Builder.Default
    private AlertPhase phase = AlertPhase.MONITORING;
    // Bắt đầu chuỗi mẫu vượt ngưỡng liên tục (null nếu mẫu gần nhất dưới ngưỡng)
    private Long overSince;
    private Long lastSampleAt;
    private String alertId;
    private Long deadline;
    // Hết COOLDOWN hoặc MUTED lúc nào
    private Long until;
    private int misses;

    public void clearAlert() {
        alertId = null;
        deadline = null;
    }
}
