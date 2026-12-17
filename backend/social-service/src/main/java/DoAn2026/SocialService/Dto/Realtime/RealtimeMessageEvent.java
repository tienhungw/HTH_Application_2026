package DoAn2026.SocialService.Dto.Realtime;

import DoAn2026.SocialService.Dto.Response.MessageResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


/**
 * Đẩy qua /user/queue/messages khi có tin mới hoặc tin bị thu hồi.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RealtimeMessageEvent {

    @Schema(example = "MESSAGE_CREATED")
    private String eventType;

    private MessageResponse message;
    @Schema(format = "uuid")
    private String conversationId;
}
