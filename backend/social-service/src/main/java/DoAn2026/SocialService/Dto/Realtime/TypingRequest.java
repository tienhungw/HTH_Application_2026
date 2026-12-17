package DoAn2026.SocialService.Dto.Realtime;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


/**
 * Gửi qua STOMP tới /app/chats.typing.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TypingRequest {

    @NotNull(message = "{validation.not_null}")
    @Schema(format = "uuid")
    private String conversationId;

    @NotNull(message = "{validation.not_null}")
    private Boolean typing;
}
