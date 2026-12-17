package DoAn2026.ClubService.Dto.Response;

import DoAn2026.Common.Enums.RunIntegrityStatus;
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
@Schema(description = "Buổi chạy đã được tính vào sự kiện")
public class EventRunResponse {

    @Schema(format = "uuid")
    private String runId;
    private long distanceMeters;
    private long durationSeconds;
    @Schema(description = "FASTEST_TIME: thời gian ước tính cho quãng đường mục tiêu; null nếu buổi chạy ngắn hơn mục tiêu")
    private Integer estimatedSeconds;

    private LocalDateTime startedAt;
    private LocalDateTime endedAt;
    // Thêm cho chống gian lận: buổi bị gắn cờ / đã bị loại khỏi sự kiện
    private RunIntegrityStatus integrityStatus;
    private boolean flagged;
    private boolean counted;
}
