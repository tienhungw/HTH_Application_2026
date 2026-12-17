package DoAn2026.ClubService.Dto.Response;

import DoAn2026.Common.Dto.UserSummaryResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
@Schema(description = "Chi tiết câu lạc bộ cho admin (thấy cả CLB đã xóa)")
public class AdminClubDetailResponse extends AdminClubSummaryResponse {

    private String description;
    private String avatarUrl;
    private Map<String, Long> roleCounts;
    private long pendingJoinRequestCount;
    private long pendingEventCount;
    @Schema(format = "uuid")
    private String sourceRequestId;
    @Schema(description = "Người gửi yêu cầu tạo CLB")
    private UserSummaryResponse requester;

    private LocalDateTime deletedAt;
}
