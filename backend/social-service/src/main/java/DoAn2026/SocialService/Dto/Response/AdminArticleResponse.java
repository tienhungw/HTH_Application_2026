package DoAn2026.SocialService.Dto.Response;

import DoAn2026.SocialService.Enums.ArticleStatus;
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
@Schema(description = "Bài báo kèm thông tin quản trị")
public class AdminArticleResponse extends ArticleDetailResponse {

    private ArticleStatus status;
    @Schema(description = "Thứ tự trên trang chủ (1 lên đầu); null khi không nổi bật")
    private Integer featuredOrder;

    @Schema(format = "uuid")
    private String authorId;
    private String authorName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
