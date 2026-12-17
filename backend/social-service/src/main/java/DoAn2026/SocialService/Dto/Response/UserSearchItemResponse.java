package DoAn2026.SocialService.Dto.Response;

import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.SocialService.Enums.RelationshipStatus;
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
@Schema(description = "Một kết quả tìm kiếm kèm quan hệ với người đang xem")
public class UserSearchItemResponse {

    private UserSummaryResponse user;
    private RelationshipStatus relationship;
}
