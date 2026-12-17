package DoAn2026.ClubService.Dto.Response;

import DoAn2026.Common.Dto.UserSummaryResponse;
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
public class TopRunnerResponse {

    private UserSummaryResponse user;
    private long distanceMeters;
    private int runCount;
}
