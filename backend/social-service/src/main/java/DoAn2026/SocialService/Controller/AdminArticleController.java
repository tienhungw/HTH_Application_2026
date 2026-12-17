package DoAn2026.SocialService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.SocialService.Dto.Request.ArticleFeaturedRequest;
import DoAn2026.SocialService.Dto.Request.ArticleRequest;
import DoAn2026.SocialService.Dto.Request.ArticleStatusRequest;
import DoAn2026.SocialService.Dto.Response.AdminArticleResponse;
import DoAn2026.SocialService.Enums.ArticleStatus;
import DoAn2026.SocialService.Service.ArticleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


/**
 * Gateway đã chặn /api/v1/admin/** với người không phải ADMIN; @PreAuthorize là lớp bảo vệ thứ hai.
 */
@RestController
@RequestMapping(ApiConstants.ADMIN_BASE + "/articles")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin - Article", description = "Admin soạn, đăng, gỡ bài và sắp bài nổi bật cho trang chủ.")
public class AdminArticleController {

    private final ArticleService articleService;
    private final MessageTranslator translator;

    @GetMapping
    @Operation(summary = "Danh sách bài báo", description = "Mọi trạng thái, sửa gần nhất trước. Lọc theo trạng thái, nổi bật, từ khóa.")
    public ApiResponse<PageResponse<AdminArticleResponse>> list(
            @RequestParam(required = false) ArticleStatus status,
            @RequestParam(required = false) Boolean featured,
            @RequestParam(required = false) @Size(max = 100, message = "{validation.size.max}") String keyword,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(articleService.searchForAdmin(status, featured, keyword, page, size),
                translator.get("social.article.list.success"));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Chi tiết bài báo")
    public ApiResponse<AdminArticleResponse> detail(@PathVariable @Positive(message = "{validation.id.positive}") Long id) {
        return ApiResponse.success(articleService.getForAdmin(id), translator.get("social.article.detail.success"));
    }

    @PostMapping
    @Operation(summary = "Tạo bài báo", description = "Bài mới ở trạng thái DRAFT, chưa nổi bật. Ảnh bìa upload trước bằng chữ ký.")
    public ResponseEntity<ApiResponse<AdminArticleResponse>> create(@Valid @RequestBody ArticleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(articleService.create(request), translator.get("social.article.created.success")));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Sửa bài báo", description = "Ghi đè toàn bộ. Đổi hoặc bỏ ảnh bìa thì ảnh cũ bị xóa trên Cloudinary.")
    public ApiResponse<AdminArticleResponse> update(@PathVariable @Positive(message = "{validation.id.positive}") Long id, @Valid @RequestBody ArticleRequest request) {
        return ApiResponse.success(articleService.update(id, request), translator.get("social.article.updated.success"));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Đăng / gỡ đăng bài",
            description = "status = PUBLISHED: đăng bài; DRAFT: gỡ đăng (đồng thời bỏ nổi bật). Bài đã ở trạng thái đó thì "
                    + "báo lỗi. Thay PATCH .../publish và .../unpublish.")
    public ApiResponse<AdminArticleResponse> changeStatus(@PathVariable @Positive(message = "{validation.id.positive}") Long id,
                                                          @Valid @RequestBody ArticleStatusRequest request) {
        if (request.getStatus() == ArticleStatus.PUBLISHED) {
            return ApiResponse.success(articleService.publish(id), translator.get("social.article.published.success"));
        }
        return ApiResponse.success(articleService.unpublish(id), translator.get("social.article.unpublished.success"));
    }

    @PatchMapping("/{id}/featured")
    @Operation(summary = "Bật/tắt nổi bật", description = "Chỉ bài đã đăng. Bật thì bắt buộc featuredOrder (1-100).")
    public ApiResponse<AdminArticleResponse> featured(@PathVariable @Positive(message = "{validation.id.positive}") Long id,
                                                      @Valid @RequestBody ArticleFeaturedRequest request) {
        return ApiResponse.success(articleService.setFeatured(id, request), translator.get("social.article.featured_updated.success"));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Xóa bài báo", description = "Ảnh bìa bị xóa trên Cloudinary.")
    public ApiResponse<Void> delete(@PathVariable @Positive(message = "{validation.id.positive}") Long id) {
        articleService.delete(id);
        return ApiResponse.success(null, translator.get("social.article.deleted.success"));
    }
}
