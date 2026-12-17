package DoAn2026.SocialService.Dto.Response;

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
@Schema(description = "Một cuộc trò chuyện 1-1")
public class ConversationResponse {

    @Schema(format = "uuid")
    private String id;
    private UserSummaryResponse otherUser;
    @Schema(description = "Hai người còn là bạn và người kia còn hoạt động")
    private boolean canSend;

    private MessageResponse lastMessage;
    private long unreadCount;
    @Schema(description = "Người kia đã xem tới seq này (hiện \"đã xem\")")
    private long otherReadSeq;

    private LocalDateTime lastMessageAt;
}
