package DoAn2026.ClubService.Dto.Activity;

import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Validator.ValidId;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO của "Hoạt động" CLB: buổi chạy thành viên chủ động chia sẻ lên CLB, và bảng xếp hạng tính trên các buổi đó.
 */
public final class ClubActivityDtos {
    private ClubActivityDtos() {}

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Chia sẻ một buổi chạy đã kết thúc của mình lên CLB")
    public static class ShareActivityRequest {
        @NotNull(message = "{validation.not_null}")
        @ValidId
        private String runId;

        @Schema(description = "Tiêu đề hiển thị (vd. \"Chạy buổi sáng\"); bỏ trống thì đặt theo giờ bắt đầu", example = "Morning Run")
        @Size(max = 100, message = "{validation.size.max}")
        private String title;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ClubActivityResponse {
        private Long id;
        private String clubId;
        private UserSummaryResponse user;
        private String runId;
        private String title;
        private long distanceMeters;
        private long durationSeconds;
        private Integer averagePaceSecondsPerKm;
        private LocalDateTime startedAt;
        @Schema(description = "Đường đã chạy, Google encoded polyline (có thể rỗng)")
        private String polyline;
        private LocalDateTime createdAt;
        @Schema(description = "Người xem xóa được (của mình, hoặc Leader / Collaborator)")
        private boolean deletable;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class LeaderboardEntry {
        private int rank;
        private UserSummaryResponse user;
        private long distanceMeters;
        private long durationSeconds;
        private long runCount;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ClubActivityLeaderboardResponse {
        @Schema(description = "WEEK hoặc MONTH")
        private String period;
        private LocalDate from;
        @Schema(description = "Ngày cuối của kỳ (tính cả ngày này)")
        private LocalDate to;
        private long totalDistanceMeters;
        private long totalDurationSeconds;
        private long totalRuns;
        private List<LeaderboardEntry> entries;
    }
}
