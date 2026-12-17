package DoAn2026.ClubService.Dto.Request;

import DoAn2026.ClubService.Enums.EventRunReviewDecision;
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
@Schema(description = "Leader/Collaborator xem xét buổi chạy bị gắn cờ trong sự kiện")
public class EventRunReviewRequest {

    @NotNull(message = "{validation.not_null}")
    @Schema(description = "ACCEPT: bỏ cờ trong sự kiện này; DISQUALIFY: loại khỏi sự kiện này", example = "DISQUALIFY")
    private EventRunReviewDecision decision;

    @Size(max = 500, message = "{validation.size.max}")
    @Schema(description = "Lý do, gửi kèm thông báo cho người chạy khi DISQUALIFY")
    private String note;
}
