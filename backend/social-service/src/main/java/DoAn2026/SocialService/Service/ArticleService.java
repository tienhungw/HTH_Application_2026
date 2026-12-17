package DoAn2026.SocialService.Service;

import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UploadSignatureResponse;
import DoAn2026.SocialService.Dto.Request.ArticleFeaturedRequest;
import DoAn2026.SocialService.Dto.Request.ArticleRequest;
import DoAn2026.SocialService.Dto.Response.AdminArticleResponse;
import DoAn2026.SocialService.Dto.Response.ArticleDetailResponse;
import DoAn2026.SocialService.Dto.Response.ArticleSummaryResponse;
import DoAn2026.SocialService.Enums.ArticleStatus;

import java.util.List;

/**
 * Bài báo cho người dùng: chỉ thấy bài đã đăng.
 */
public interface ArticleService {

    List<ArticleSummaryResponse> getFeatured(int limit);

    PageResponse<ArticleSummaryResponse> getArticles(String keyword, int page, int size);

    // Chỉ bài đã đăng; bài nháp trả ARTICLE_NOT_FOUND
    ArticleDetailResponse getArticle(Long id);

    // ---------- Admin: soạn, đăng, gỡ và sắp bài nổi bật cho trang chủ ----------


    PageResponse<AdminArticleResponse> searchForAdmin(ArticleStatus status, Boolean featured, String keyword, int page, int size);

    // Mọi trạng thái (kể cả nháp)
    AdminArticleResponse getForAdmin(Long id);

    // Bài mới luôn ở DRAFT, chưa nổi bật
    AdminArticleResponse create(ArticleRequest request);

    AdminArticleResponse update(Long id, ArticleRequest request);

    AdminArticleResponse publish(Long id);

    // Gỡ đăng thì đồng thời bỏ nổi bật
    AdminArticleResponse unpublish(Long id);

    AdminArticleResponse setFeatured(Long id, ArticleFeaturedRequest request);

    void delete(Long id);

    UploadSignatureResponse createCoverSignature();
}
