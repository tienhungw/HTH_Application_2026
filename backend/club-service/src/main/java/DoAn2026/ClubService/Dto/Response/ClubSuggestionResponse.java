package DoAn2026.ClubService.Dto.Response;

import DoAn2026.ClubService.Enums.ClubVisibility;
import DoAn2026.Common.Dto.UserSummaryResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Câu lạc bộ được gợi ý (chỉ thông tin công khai)")
public class ClubSuggestionResponse {

    @Schema(format = "uuid")
    private String id;
    private String name;
    private String avatarUrl;
    @Schema(description = "Cắt còn 200 ký tự")
    private String description;

    private ClubVisibility visibility;
    private int publishedEventCount;
    private BigDecimal participationRate;
    private int friendCount;
    @Schema(description = "Tối đa 3 người bạn là thành viên")
    private List<UserSummaryResponse> sampleFriends;

    @Schema(description = "FRIENDS: có bạn bè là thành viên; ACTIVE: hoạt động nhiều gần đây; POPULAR: CLB công khai đông người")
    private String reason;
}
