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
@Schema(description = "Số thông báo chưa đọc (badge icon chuông)")
public class UnreadNotificationCountResponse {

    private long unreadCount;
}
