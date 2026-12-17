package DoAn2026.ClubService.Dto.Response;

import DoAn2026.ClubService.Enums.ClubEventPhase;
import DoAn2026.ClubService.Enums.ClubEventType;
import DoAn2026.Common.Dto.PageResponse;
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
@Schema(description = "Bảng xếp hạng của một sự kiện")
public class LeaderboardResponse {

    @Schema(format = "uuid")
    private String eventId;
    private ClubEventType type;
    private Integer targetDistanceMeters;
    private ClubEventPhase phase;
    private int participantCount;
    private PageResponse<LeaderboardEntryResponse> entries;
    @Schema(description = "Dòng của người đang xem (không phụ thuộc trang); null nếu chưa tham gia")
    private LeaderboardEntryResponse me;
}
