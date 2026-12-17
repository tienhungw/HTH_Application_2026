package DoAn2026.ClubService.Dto.Response;

import DoAn2026.ClubService.Enums.ClubRequestStatus;
import DoAn2026.ClubService.Enums.ClubVisibility;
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
@Schema(description = "Yêu cầu tạo câu lạc bộ")
public class ClubRequestResponse {

    @Schema(format = "uuid")
    private String id;
    private String name;
    private String description;
    private ClubVisibility visibility;
    private String avatarUrl;
    private ClubRequestStatus status;
    private String rejectReason;
    @Schema(format = "uuid", description = "CLB được tạo khi yêu cầu được duyệt")
    private String clubId;

    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
}
