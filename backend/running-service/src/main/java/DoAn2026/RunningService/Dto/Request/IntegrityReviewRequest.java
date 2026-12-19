package DoAn2026.RunningService.Dto.Request;

import DoAn2026.RunningService.Enums.IntegrityDecision;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
@Schema(description = "Kết luận của admin cho buổi chạy bị gắn cờ")
public class IntegrityReviewRequest {

    @NotNull(message = "{validation.not_null}")
    @Schema(example = "CONFIRMED_CHEAT")
    private IntegrityDecision decision;

    @Size(max = 500, message = "{validation.size.max}")
    private String note;
}
