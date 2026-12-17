package DoAn2026.ClubService.Dto.Response;

import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Enums.InvitationStatus;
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
@Schema(description = "Lời mời vào câu lạc bộ")
public class InvitationResponse {
    private Long id;
    private ClubSummaryResponse club;
    private UserSummaryResponse inviter;
    private UserSummaryResponse invitee;
    @Schema(description = "Lời mời đã quá hạn hiển thị EXPIRED kể cả khi job chưa quét")
    private InvitationStatus status;
    @Schema(description = "Vai trò khi chấp nhận: MEMBER hoặc COLLABORATOR (mời làm cộng tác viên lúc tạo CLB)")
    private ClubRole role;

    private LocalDateTime expiresAt;
    private LocalDateTime respondedAt;
    private LocalDateTime createdAt;
}
