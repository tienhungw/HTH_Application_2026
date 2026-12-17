package DoAn2026.ClubService.Dto.Response;

import DoAn2026.ClubService.Enums.ClubEventPhase;
import DoAn2026.ClubService.Enums.ClubEventStatus;
import DoAn2026.ClubService.Enums.ClubEventType;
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
@Schema(description = "Sự kiện của câu lạc bộ. Thời gian dạng UTC")
public class ClubEventResponse {

    @Schema(format = "uuid")
    private String id;
    @Schema(format = "uuid")
    private String clubId;
    private String clubName;
    private String name;
    private String description;
    private String coverUrl;
    private ClubEventType type;
    @Schema(description = "Chỉ có với FASTEST_TIME")
    private Integer targetDistanceMeters;

    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private Integer maxParticipants;
    private int participantCount;
    private ClubEventStatus status;
    @Schema(description = "Tính từ thời gian: UPCOMING, ONGOING, ENDED")
    private ClubEventPhase phase;

    @Schema(description = "Lý do từ chối / hủy")
    private String statusReason;

    private UserSummaryResponse creator;
    private UserSummaryResponse reviewedBy;
    private LocalDateTime publishedAt;
    @Schema(description = "Đang tạm dừng từ lúc này (null = không tạm dừng)")
    private LocalDateTime pausedAt;
    @Schema(description = "Người đang xem đã tham gia chưa")
    private boolean joined;

    private LocalDateTime createdAt;
}
