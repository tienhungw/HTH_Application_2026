package DoAn2026.RunningService.Dto.Request;

import DoAn2026.RunningService.Enums.RunRatingTag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.ArrayList;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor

@Schema(description = "Đánh giá buổi chạy: sao, nhãn, nhận xét")
public class RunRatingRequest {

    @Schema(description = "1–5 sao")
    @NotNull(message = "{running.validation.rating}")
    @Min(value = 1, message = "{running.validation.rating}")
    @Max(value = 5, message = "{running.validation.rating}")
    private Integer rating;

    @Schema(description = "Tối đa 5 nhãn, trùng thì bỏ")
    @Size(max = 5, message = "{running.validation.rating_tags}")
    private List<RunRatingTag> tags = new ArrayList<>();

    @Size(max = 500, message = "{running.validation.rating_comment}")
    private String comment;
}
