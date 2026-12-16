package DoAn2026.DeviceService.Dto.Response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Một lần IMPOSSIBLE_TRAVEL trong lịch sử thiết bị (API nội bộ).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InternalDeviceAnomalyResponse {
    private LocalDateTime detectedAt;
    // Người đang dùng thiết bị lúc đó (null nếu ngoài buổi chạy)
    @Schema(format = "uuid")
    private String userId;
    private String detail;
}
