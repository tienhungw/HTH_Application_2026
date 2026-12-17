package DoAn2026.ClubService.Dto.Response;

import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.Common.Dto.UserSummaryResponse;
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
@Schema(description = "Một thành viên của câu lạc bộ")
public class ClubMemberResponse {
    private Long memberId;
    private UserSummaryResponse user;
    private ClubRole role;
    private LocalDateTime joinedAt;
}
