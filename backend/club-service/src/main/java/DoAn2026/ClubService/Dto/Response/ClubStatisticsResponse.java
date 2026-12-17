package DoAn2026.ClubService.Dto.Response;

import DoAn2026.Common.Dto.MonthlyCountResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Thống kê một câu lạc bộ")
public class ClubStatisticsResponse {

    private LocalDateTime foundedAt;
    private int memberCount;
    @Schema(description = "Luôn đủ LEADER, COLLABORATOR, MEMBER")
    private Map<String, Long> roleCounts;

    private long newMembersLast30Days;
    @Schema(description = "6 tháng gần nhất (giờ Việt Nam), chỉ đếm thành viên còn trong CLB")
    private List<MonthlyCountResponse> newMembersByMonth;

    private int publishedEventCount;
    private long ongoingEventCount;
    private long upcomingEventCount;
    @Schema(description = "% thành viên hiện tại từng tham gia ít nhất một sự kiện đã đăng; 0 khi chưa có sự kiện", example = "75.00")
    private BigDecimal participationRate;

    private long totalEventDistanceMeters;
    @Schema(description = "Tối đa 5 người chạy nhiều nhất trong các sự kiện của CLB 30 ngày qua")
    private List<TopRunnerResponse> topRunnersLast30Days;
}
