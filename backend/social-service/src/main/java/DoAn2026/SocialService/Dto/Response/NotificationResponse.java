package DoAn2026.SocialService.Dto.Response;

import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.SocialService.Enums.NotificationType;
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
@Schema(description = "Một thông báo trong app")
public class NotificationResponse {
    private Long id;
    private NotificationType type;
    @Schema(description = "Đã dịch theo Accept-Language")
    private String title;

    private String body;
    private UserSummaryResponse actor;
    @Schema(description = "Loại đối tượng để app mở đúng màn hình", example = "FRIEND_REQUEST")
    private String referenceType;

    private String referenceId;
    private boolean read;
    private LocalDateTime createdAt;
}
