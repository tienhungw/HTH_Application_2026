package DoAn2026.SocialService.Dto.Response;

import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.SocialService.Enums.RelationshipStatus;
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
@Schema(description = "Quan hệ giữa người đang xem và một người khác")
public class RelationshipResponse {

    private UserSummaryResponse user;
    @Schema(description = "SELF khi xem chính mình")
    private RelationshipStatus relationship;

    private long friendCount;
    @Schema(description = "null nếu không phải bạn bè")
    private LocalDateTime friendsSince;
}
