package DoAn2026.ClubService.Dto.Response;

import DoAn2026.Common.Dto.MonthlyCountResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Thống kê toàn hệ thống cho trang quản trị câu lạc bộ")
public class AdminClubStatisticsResponse {

    @Schema(description = "Đủ ACTIVE, SUSPENDED, DELETED")
    private Map<String, Long> clubsByStatus;

    @Schema(description = "CLB chưa xóa, đủ PUBLIC, PRIVATE")
    private Map<String, Long> clubsByVisibility;

    @Schema(description = "12 tháng gần nhất theo ngày thành lập (giờ Việt Nam)")
    private List<MonthlyCountResponse> newClubsByMonth;

    private Map<String, Long> requestsByStatus;
    private long totalMemberships;
    private Map<String, Long> eventsByStatus;
    private Map<String, Long> eventsByType;
    private long totalEventParticipants;
    private long totalEventDistanceMeters;
    private List<AdminClubSummaryResponse> topClubsByMembers;
    private List<AdminClubSummaryResponse> topClubsByEvents;
}
