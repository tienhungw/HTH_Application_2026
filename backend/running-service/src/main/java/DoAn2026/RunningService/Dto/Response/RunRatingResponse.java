package DoAn2026.RunningService.Dto.Response;

import DoAn2026.RunningService.Enums.RunRatingTag;

import java.time.LocalDateTime;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Đánh giá buổi chạy")
public class RunRatingResponse {

    @Schema(format = "uuid")
    private String runId;

    private int rating;

    private List<RunRatingTag> tags;

    private String comment;

    @Schema(description = "Sửa được tới thời điểm này (24 giờ sau khi kết thúc)")
    private LocalDateTime editableUntil;
}
