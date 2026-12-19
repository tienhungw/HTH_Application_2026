package DoAn2026.RunningService.Dto.Realtime;

import java.time.LocalDateTime;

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
@Schema(description = "Cảnh báo nhịp tim đang mở (app mở lại giữa lúc cảnh báo vẫn hiện đúng)")
public class HeartRateAlertInfo {

    @Schema(format = "uuid")
    private String alertId;

    @Schema(description = "Lần thứ mấy liên tục")
    private int attempt;

    @Schema(description = "Hết hạn bấm Tắt")
    private LocalDateTime deadline;
}
