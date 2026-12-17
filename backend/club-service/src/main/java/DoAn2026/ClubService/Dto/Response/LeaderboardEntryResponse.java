package DoAn2026.ClubService.Dto.Response;

import DoAn2026.Common.Dto.UserSummaryResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Một dòng bảng xếp hạng")
public class LeaderboardEntryResponse {

    @Schema(description = "Cùng thành tích thì cùng hạng; null nếu chưa có thành tích")
    private Integer rank;

    private UserSummaryResponse user;
    private long totalDistanceMeters;
    private int runCount;
    @Schema(description = "FASTEST_TIME: thời gian ước tính theo nhịp trung bình của buổi chạy đủ quãng đường mục tiêu")
    private Integer bestTimeSeconds;

    @Schema(description = "Lúc đạt thành tích hiện tại; cùng hạng thì ai đạt trước đứng trên")
    private LocalDateTime achievedAt;

    @Schema(description = "Có buổi chạy được tính đang bị gắn cờ nghi gian lận (vẫn xếp hạng như thường)")
    private boolean flagged;

    @Schema(description = "Mã lý do của các buổi bị gắn cờ, ví dụ SUSTAINED_HIGH_SPEED")
    private List<String> flagReasons;
}
