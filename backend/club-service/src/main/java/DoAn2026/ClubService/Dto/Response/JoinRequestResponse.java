package DoAn2026.ClubService.Dto.Response;

import DoAn2026.ClubService.Enums.JoinRequestStatus;
import DoAn2026.Common.Dto.UserSummaryResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Yêu cầu tham gia câu lạc bộ riêng tư")
public class JoinRequestResponse {
    private Long id;
    @Schema(format = "uuid")
    private String clubId;
    private UserSummaryResponse user;
    private String message;
    private JoinRequestStatus status;
    private UserSummaryResponse reviewedBy;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
}
