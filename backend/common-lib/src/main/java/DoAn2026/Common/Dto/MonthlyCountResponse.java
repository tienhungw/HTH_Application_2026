package DoAn2026.Common.Dto;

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
public class MonthlyCountResponse {

    @Schema(description = "Tháng theo giờ Việt Nam", example = "2026-10")
    private String month;

    private long count;
}
