package DoAn2026.ClubService.Dto.Response;

import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Enums.ClubVisibility;
import DoAn2026.ClubService.Enums.MembershipStatus;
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
@Schema(description = "Câu lạc bộ trong danh sách")
public class ClubSummaryResponse {

    @Schema(format = "uuid")
    private String id;
    @Schema(example = "CLB0001")
    private String clubCode;

    private String name;
    @Schema(description = "Cắt còn 200 ký tự trong danh sách; đầy đủ ở chi tiết")
    private String description;

    private ClubVisibility visibility;
    private String avatarUrl;
    private int memberCount;
    private int publishedEventCount;
    private LocalDateTime foundedAt;
    @Schema(description = "Vai trò của người đang xem; null nếu không phải thành viên")
    private ClubRole myRole;

    private MembershipStatus myStatus;
}
