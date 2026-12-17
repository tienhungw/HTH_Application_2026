package DoAn2026.ClubService.Dto.Response;

import DoAn2026.ClubService.Enums.EventRunReviewDecision;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Enums.RunIntegrityStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Buổi chạy bị gắn cờ (hoặc đã được xem xét) trong sự kiện")
public class FlaggedEventRunResponse {
    @Schema(format = "uuid")
    private String runId;
    private UserSummaryResponse user;
    private long distanceMeters;
    private long durationSeconds;
    private LocalDateTime startedAt;
    private LocalDateTime endedAt;
    @Schema(description = "Trạng thái toàn hệ thống theo Running: SUSPECTED | CLEARED | CONFIRMED_CHEAT")
    private RunIntegrityStatus integrityStatus;
    private List<String> integrityReasons;
    @Schema(description = "Kết quả xem xét trong sự kiện này (null nếu chưa xem xét)")
    private EventRunReviewDecision reviewDecision;
    @Schema(format = "uuid")
    private String reviewedBy;
    private LocalDateTime reviewedAt;
    private String reviewNote;
    @Schema(description = "Buổi chạy còn được tính trong sự kiện")
    private boolean counted;
}
