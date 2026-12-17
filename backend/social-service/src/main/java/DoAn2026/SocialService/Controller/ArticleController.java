package DoAn2026.SocialService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.SocialService.Dto.Response.ArticleDetailResponse;
import DoAn2026.SocialService.Dto.Response.ArticleSummaryResponse;
import DoAn2026.SocialService.Service.ArticleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(ApiConstants.API_BASE + "/articles")
@RequiredArgsConstructor
@Tag(name = "Article", description = "Bài báo trên trang chủ. Chỉ thấy bài đã đăng; nội dung là Markdown, app tự render.")
public class ArticleController {

    private final ArticleService articleService;
    private final MessageTranslator translator;

    @GetMapping("/featured")
    @Operation(summary = "Bài nổi bật", description = "Theo thứ tự admin sắp (1 lên đầu), cùng thứ tự thì bài mới đăng trước.")
    public ApiResponse<List<ArticleSummaryResponse>> featured(
            @RequestParam(defaultValue = "5") @Min(value = 1, message = "{validation.min}")
            @Max(value = 10, message = "{validation.max}") int limit) {
        return ApiResponse.success(articleService.getFeatured(limit), translator.get("social.article.featured.success"));
    }

    @GetMapping
    @Operation(summary = "Danh sách bài báo", description = "Mới đăng trước; keyword tìm trong tiêu đề và tóm tắt.")
    public ApiResponse<PageResponse<ArticleSummaryResponse>> list(
            @RequestParam(required = false) @Size(max = 100, message = "{validation.size.max}") String keyword,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(articleService.getArticles(keyword, page, size), translator.get("social.article.list.success"));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Chi tiết bài báo", description = "Bài chưa đăng trả ARTICLE_NOT_FOUND.")
    public ApiResponse<ArticleDetailResponse> detail(@PathVariable @Positive(message = "{validation.id.positive}") Long id) {
        return ApiResponse.success(articleService.getArticle(id), translator.get("social.article.detail.success"));
    }
}
