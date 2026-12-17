package DoAn2026.ClubService.Dto.Response;

import DoAn2026.Common.Dto.UserSummaryResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
@Schema(description = "Thông tin công khai của câu lạc bộ (người ngoài cũng xem được)")
public class ClubDetailResponse extends ClubSummaryResponse {

    private UserSummaryResponse leader;
    @Schema(description = "Người đang xem có phải thành viên không")
    private boolean member;
}
