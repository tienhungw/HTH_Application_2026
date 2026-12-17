package DoAn2026.SocialService.Dto.Realtime;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


/**
 * Đẩy qua /user/queue/typing khi người kia đang nhập.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TypingEvent {

    @Schema(format = "uuid")
    private String conversationId;
    @Schema(format = "uuid")
    private String userId;
    private boolean typing;
}
