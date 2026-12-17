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
@Schema(description = "Yêu cầu tạo câu lạc bộ kèm thông tin cho admin")
public class AdminClubRequestResponse extends ClubRequestResponse {

    private UserSummaryResponse requester;
    private UserSummaryResponse reviewedBy;
    @Schema(description = "Số CLB người gửi đang làm Leader, để admin cân nhắc khi duyệt")
    private int requesterLedClubCount;
}
