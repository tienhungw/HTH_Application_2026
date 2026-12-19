package DoAn2026.RunningService.Dto.Request;

import DoAn2026.RunningService.Validator.ValidTimeRange;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ValidTimeRange
@Schema(description = "Lọc lịch sử chạy theo thời điểm bắt đầu")
public class RunHistoryQuery implements ValidTimeRange.TimeRange {

    @Schema(description = "Từ thời điểm (ISO-8601), tùy chọn")
    private LocalDateTime from;

    @Schema(description = "Tới thời điểm, tùy chọn")
    private LocalDateTime to;

    @Min(value = 0, message = "{running.validation.page}")
    private int page = 0;

    @Min(value = 1, message = "{running.validation.size}")
    @Max(value = 100, message = "{running.validation.size}")
    private int size = 20;

    @Schema(description = "true: mỗi buổi kèm trackPreview (đường đã chạy rút gọn, GeoJSON) để vẽ bản đồ nhỏ; mặc định false")
    private boolean withTrack = false;
}
