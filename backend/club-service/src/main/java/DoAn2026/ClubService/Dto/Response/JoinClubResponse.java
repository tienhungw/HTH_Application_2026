package DoAn2026.ClubService.Dto.Response;

import DoAn2026.ClubService.Enums.MembershipStatus;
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
public class JoinClubResponse {

    @Schema(description = "MEMBER: đã vào CLB; JOIN_REQUESTED: CLB riêng tư, chờ duyệt")
    private MembershipStatus status;

    @Schema(description = "Có khi status = MEMBER")
    private ClubMemberResponse member;

    @Schema(description = "Có khi status = JOIN_REQUESTED")
    private Long joinRequestId;
}
