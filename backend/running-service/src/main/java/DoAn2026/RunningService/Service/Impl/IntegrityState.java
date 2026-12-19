package DoAn2026.RunningService.Service.Impl;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Trạng thái phát hiện gian lận của một buổi chạy, lưu JSON ở Redis (running:integrity:{runId}).
 * Chỉ giữ các điểm được chấp nhận trong cửa sổ 60 giây (khoảng 30 điểm), không đọc database mỗi bản tin.
 */
@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
class IntegrityState {

    private List<Sample> samples = new ArrayList<>();
    // SUSTAINED_HIGH_SPEED: tốc độ trung bình trượt bắt đầu vượt ngưỡng từ lúc này (epoch millis) và quãng đường lúc đó
    private Long highSpeedSince;
    private Double highSpeedSinceCumM;
    // Khoảng nghi ngờ đang mở theo lý do (gộp khoảng liên tiếp cùng lý do)
    private Map<String, OpenFlag> open = new HashMap<>();
    // Lần cảnh báo realtime cuối theo lý do (epoch millis)
    private Map<String, Long> lastWarnAt = new HashMap<>();

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Sample {
        private long at;
        private double cumulativeM;
        private Integer heartRate;
        private int segment;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class OpenFlag {
        // id dòng run_integrity_flags; null khi vừa mở, chưa lưu
        private Long flagId;
        private long startAt;
        private double startCumM;
        private long endAt;
        private double endCumM;
        private double maxSpeedKmh;
        private Double avgHeartRate;

        public double distanceM() {
            return Math.max(0, endCumM - startCumM);
        }

        public double avgSpeedKmh() {
            double seconds = (endAt - startAt) / 1000.0;
            return seconds <= 0 ? 0 : distanceM() / seconds * 3.6;
        }
    }
}
