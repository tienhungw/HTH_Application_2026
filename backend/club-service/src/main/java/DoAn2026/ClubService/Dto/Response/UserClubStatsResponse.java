package DoAn2026.ClubService.Dto.Response;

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
public class UserClubStatsResponse {

    @Schema(description = "Số CLB đang hoạt động người này tham gia")
    private long joinedClubCount;

    @Schema(description = "Số CLB đang hoạt động người này làm Leader")
    private long ledClubCount;
}
