package DoAn2026.SocialService.Dto.Response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
@Schema(description = "Bài báo trong danh sách (không có nội dung)")
public class ArticleSummaryResponse {
    private Long id;
    private String title;
    private String summary;
    private String coverUrl;
    @Schema(description = "Link bài gốc nếu bài được tổng hợp từ nguồn khác")
    private String sourceUrl;

    private boolean featured;
    private LocalDateTime publishedAt;
}
