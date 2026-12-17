package DoAn2026.SocialService.Dto.Realtime;

import DoAn2026.SocialService.Dto.Response.NotificationResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Đẩy qua /user/queue/notifications khi có thông báo mới.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RealtimeNotificationEvent {

    private NotificationResponse notification;
    @Schema(description = "Số thông báo chưa đọc sau khi có thông báo này")
    private long unreadCount;
}
