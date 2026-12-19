package DoAn2026.RunningService.Dto.Response;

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
@Schema(description = "Tốc độ trung bình của người dùng (Route đổi calo sang km)")
public class PaceProfileResponse {

    @Schema(description = "Null khi chưa có buổi chạy hợp lệ")
    private Double averageSpeedKmh;

    private int sampleSize;
}
