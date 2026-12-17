package DoAn2026.SocialService.Dto.Response;

import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.SocialService.Enums.RunInvitationStatus;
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
@Schema(description = "Lời mời chạy cùng")
public class RunInvitationResponse {
    private Long id;
    private UserSummaryResponse inviter;
    private UserSummaryResponse invitee;
    private String message;
    private LocalDateTime scheduledAt;
    private String routeId;
    private Integer routeDistanceMeters;
    private String routePolyline;
    private RunInvitationStatus status;
    private LocalDateTime expiresAt;
    private LocalDateTime respondedAt;
    private LocalDateTime createdAt;
}
