package DoAn2026.ClubService.Dto.Response;

import DoAn2026.ClubService.Enums.ClubStatus;
import DoAn2026.ClubService.Enums.ClubVisibility;
import DoAn2026.Common.Dto.UserSummaryResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
@Schema(description = "Câu lạc bộ trong danh sách của admin")
public class AdminClubSummaryResponse {

    @Schema(format = "uuid")
    private String id;
    private String clubCode;
    private String name;
    private ClubVisibility visibility;
    private ClubStatus status;
    @Schema(description = "Lý do tạm khóa / xóa")
    private String statusReason;

    private int memberCount;
    private int publishedEventCount;
    private UserSummaryResponse leader;
    private LocalDateTime foundedAt;
}
