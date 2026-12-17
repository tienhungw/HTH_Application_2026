package DoAn2026.SocialService.Dto.Realtime;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Đẩy qua /user/queue/read-receipts khi người kia đánh dấu đã xem.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReadReceiptEvent {

    @Schema(format = "uuid")
    private String conversationId;
    @Schema(format = "uuid")
    private String readerId;
    private long readSeq;
    private LocalDateTime readAt;
}
