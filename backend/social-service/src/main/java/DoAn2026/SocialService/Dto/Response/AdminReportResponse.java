package DoAn2026.SocialService.Dto.Response;

import DoAn2026.Common.Dto.UserSummaryResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
@Schema(description = "Báo cáo kèm thông tin cho admin xử lý")
public class AdminReportResponse extends ReportResponse {

    private UserSummaryResponse reporter;
    @Schema(description = "Bản chụp đối tượng lúc gửi báo cáo (vẫn còn khi tin bị thu hồi, người dùng đổi tên...)")
    private Map<String, Object> targetSnapshot;

    private UserSummaryResponse handledBy;
    private LocalDateTime updatedAt;
}
