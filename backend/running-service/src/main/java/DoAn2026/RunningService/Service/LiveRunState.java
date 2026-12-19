package DoAn2026.RunningService.Service;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * Trạng thái đang chạy giữ trong Redis (đọc/ghi mỗi bản tin): điểm mốc để nối đoạn, đoạn hiện tại,
 * nhịp tim hiện tại, cửa sổ tính nhịp độ. Mất Redis thì LiveRunStore dựng lại từ database.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LiveRunState {

    private String runId;
    // Điểm được chấp nhận gần nhất (mốc để tính đoạn tiếp theo)
    private Double lastLat;
    private Double lastLng;
    private Long lastAcceptedAt;
    // Đoạn chứa điểm mốc: khác đoạn hiện tại nghĩa là vừa tiếp tục chạy, điểm tới sẽ là mốc mới
    private Integer lastAcceptedSegment;
    private int segmentIndex;
    private Integer currentHeartRate;
    @Builder.Default
    private boolean deviceConnected = true;
    @Builder.Default
    private List<WindowPoint> window = new ArrayList<>();
    // Điểm mốc đã lưu gần nhất vào run_track_points (KeyframePolicy): thời điểm, vị trí, hướng, nhịp tim
    private Long kfAt;
    private Double kfLat;
    private Double kfLng;
    private Double kfHeading;
    private Integer kfHeartRate;
    // Đoạn (lần tạm dừng) đã lưu điểm tạm dừng có tọa độ đầu tiên
    private Integer kfPausedSegment;

    public boolean hasAnchorInCurrentSegment() {
        return lastAcceptedAt != null && lastLat != null && lastAcceptedSegment != null
                && lastAcceptedSegment == segmentIndex;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WindowPoint {
        private long recordedAt;
        private double cumulativeM;
    }
}
