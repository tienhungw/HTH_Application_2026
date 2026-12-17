package DoAn2026.SocialService.Mapper;

import DoAn2026.SocialService.Dto.Response.AdminArticleResponse;
import DoAn2026.SocialService.Dto.Response.ArticleDetailResponse;
import DoAn2026.SocialService.Dto.Response.ArticleSummaryResponse;
import DoAn2026.SocialService.Entity.Article;

public final class ArticleMapper {
    private ArticleMapper() {}

    public static ArticleSummaryResponse toSummary(Article article) {
        return ArticleSummaryResponse.builder()
                .id(article.getId())
                .title(article.getTitle())
                .summary(article.getSummary())
                .coverUrl(article.getCoverUrl())
                .sourceUrl(article.getSourceUrl())
                .featured(article.isFeatured())
                .publishedAt(article.getPublishedAt())
                .build();
    }

    public static ArticleDetailResponse toDetail(Article article) {
        return ArticleDetailResponse.builder()
                .id(article.getId())
                .title(article.getTitle())
                .summary(article.getSummary())
                .coverUrl(article.getCoverUrl())
                .sourceUrl(article.getSourceUrl())
                .featured(article.isFeatured())
                .publishedAt(article.getPublishedAt())
                .content(article.getContent())
                .build();
    }

    public static AdminArticleResponse toAdmin(Article article, String authorName) {
        return AdminArticleResponse.builder()
                .id(article.getId())
                .title(article.getTitle())
                .summary(article.getSummary())
                .coverUrl(article.getCoverUrl())
                .sourceUrl(article.getSourceUrl())
                .featured(article.isFeatured())
                .publishedAt(article.getPublishedAt())
                .content(article.getContent())
                .status(article.getStatus())
                .featuredOrder(article.getFeaturedOrder() == null ? null : article.getFeaturedOrder().intValue())
                .authorId(article.getAuthorId())
                .authorName(authorName)
                .createdAt(article.getCreatedAt())
                .updatedAt(article.getUpdatedAt())
                .build();
    }
}
