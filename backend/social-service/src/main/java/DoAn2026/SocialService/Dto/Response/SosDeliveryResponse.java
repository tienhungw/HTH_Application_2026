package DoAn2026.SocialService.Dto.Response;

import DoAn2026.SocialService.Enums.SosChannel;
import DoAn2026.SocialService.Enums.SosDeliveryStatus;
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
@Schema(description = "Kết quả gửi SOS qua một kênh tới một người nhận")
public class SosDeliveryResponse {

    private SosChannel channel;
    @Schema(description = "SMS: số điện thoại đã che; PUSH: tên hiển thị của người bạn", example = "0912***678")
    private String recipient;

    @Schema(description = "true: tin báo đã an toàn gửi khi đóng cảnh báo")
    private boolean followUp;

    private SosDeliveryStatus status;
    private LocalDateTime createdAt;
}
