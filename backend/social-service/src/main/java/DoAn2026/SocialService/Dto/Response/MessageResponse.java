package DoAn2026.SocialService.Dto.Response;

import DoAn2026.SocialService.Entity.RouteSnapshot;
import DoAn2026.SocialService.Enums.MessageType;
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
@Schema(description = "Một tin nhắn")
public class MessageResponse {

    @Schema(format = "uuid")
    private String id;
    @Schema(format = "uuid")
    private String conversationId;
    @Schema(description = "Số thứ tự tăng dần trong cuộc trò chuyện")
    private long seq;

    @Schema(format = "uuid")
    private String senderId;
    @Schema(format = "uuid")
    private String clientMessageId;
    private MessageType type;
    private String content;
    private String mediaUrl;
    private Integer mediaDurationSeconds;
    private RouteSnapshot route;
    private boolean recalled;
    private LocalDateTime createdAt;
}
