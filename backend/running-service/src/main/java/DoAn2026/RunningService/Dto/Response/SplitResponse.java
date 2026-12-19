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
@Schema(description = "Thời gian chạy một km")
public class SplitResponse {

    private int kmIndex;

    private int durationSeconds;

    private Integer averageHeartRate;
}
