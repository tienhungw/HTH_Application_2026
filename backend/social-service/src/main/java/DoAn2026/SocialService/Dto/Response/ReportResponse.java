package DoAn2026.SocialService.Dto.Response;

import DoAn2026.SocialService.Enums.ReportStatus;
import DoAn2026.SocialService.Enums.ReportType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
@Schema(description = "Phản hồi / khiếu nại / báo cáo của người dùng")
public class ReportResponse {
    private Long id;
    private ReportType type;
    @Schema(description = "Id người dùng, tin nhắn hoặc CLB bị báo cáo")
    private String targetId;

    private String title;
    private String content;
    @Schema(description = "Link ảnh minh chứng (tối đa 3)")
    private List<String> attachments;

    private ReportStatus status;
    @Schema(description = "Ghi chú của admin khi xử lý")
    private String adminNote;

    private LocalDateTime handledAt;
    private LocalDateTime createdAt;
}
