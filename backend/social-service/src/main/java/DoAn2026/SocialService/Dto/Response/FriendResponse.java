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
@Schema(description = "Một người bạn")
public class FriendResponse {

    private UserSummaryResponse user;
    private LocalDateTime friendsSince;
    @Schema(description = "Đang có kết nối realtime với ứng dụng")
    private boolean online;
}
