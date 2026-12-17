package DoAn2026.SocialService.Dto.Response;

import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.SocialService.Enums.FriendshipStatus;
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
@Schema(description = "Lời mời kết bạn")
public class FriendRequestResponse {

    @Schema(description = "Người kia (không phải người đang xem)")
    private UserSummaryResponse user;

    private FriendshipStatus status;
    private boolean sentByMe;
    private LocalDateTime createdAt;
    private LocalDateTime acceptedAt;
}
