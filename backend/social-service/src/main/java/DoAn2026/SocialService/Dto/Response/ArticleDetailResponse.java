package DoAn2026.SocialService.Dto.Response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
@Schema(description = "Bài báo đầy đủ")
public class ArticleDetailResponse extends ArticleSummaryResponse {

    @Schema(description = "Markdown nguyên văn, app tự render")
    private String content;
}
