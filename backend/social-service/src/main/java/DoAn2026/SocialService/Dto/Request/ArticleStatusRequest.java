package DoAn2026.SocialService.Dto.Request;

import DoAn2026.SocialService.Enums.ArticleStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Đăng hoặc gỡ đăng bài (thay PATCH /admin/articles/{id}/publish và /unpublish).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Trạng thái mới của bài báo")
public class ArticleStatusRequest {

    @Schema(description = "PUBLISHED: đăng; DRAFT: gỡ đăng (bỏ luôn nổi bật)", example = "PUBLISHED")
    @NotNull(message = "{validation.not_null}")
    private ArticleStatus status;
}
