package DoAn2026.ClubService.Dto.Response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
@Schema(description = "Sự kiện mình đã tham gia kèm thành tích hiện tại")
public class MyClubEventResponse extends ClubEventResponse {

    @Schema(description = "Thứ hạng hiện tại; null nếu chưa có thành tích")
    private Integer myRank;

    private long myTotalDistanceMeters;
    @Schema(description = "FASTEST_TIME: thời gian tốt nhất (ước tính theo nhịp trung bình)")
    private Integer myBestTimeSeconds;
}
