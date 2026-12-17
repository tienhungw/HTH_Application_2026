package DoAn2026.SocialService.Dto.Response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Số tin chat chưa đọc (badge tab chat)")
public class UnreadCountResponse {

    @Schema(description = "Số cuộc trò chuyện còn tin chưa đọc")
    private long conversationsWithUnread;

    @Schema(description = "Tổng số tin chưa đọc ở mọi cuộc trò chuyện")
    private long totalUnreadMessages;
}
