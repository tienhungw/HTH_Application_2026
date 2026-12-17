package DoAn2026.ClubService.Dto.Response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Buổi tập chung lặp lại hằng tuần")
public class ClubScheduleResponse {
    private Long id;
    private String title;
    @Schema(description = "1 = Thứ Hai ... 7 = Chủ Nhật")
    private int dayOfWeek;

    @Schema(description = "Giờ Việt Nam", example = "05:30")
    private String startTime;

    private int durationMinutes;
    private String locationName;
    private Double latitude;
    private Double longitude;
    private String note;
    private boolean active;
    @Schema(description = "Lần diễn ra kế tiếp (UTC, tính theo giờ Việt Nam); null nếu đã tắt")
    private LocalDateTime nextOccurrenceAt;
}
