package DoAn2026.SocialService.Repository;

import DoAn2026.Common.Utils.TextUtils;
import DoAn2026.SocialService.Entity.Article;
import DoAn2026.SocialService.Enums.ArticleStatus;
import org.springframework.data.jpa.domain.Specification;

/**
 * Điều kiện lọc bài báo. Tham số null thì bỏ điều kiện đó (Specification.where bỏ qua null).
 */
public final class ArticleSpecifications {
    private ArticleSpecifications() {}

    private static final char ESCAPE = '\\';

    public static Specification<Article> status(ArticleStatus status) {
        return status == null ? null : (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Article> featured(Boolean featured) {
        return featured == null ? null : (root, query, cb) -> cb.equal(root.get("featured"), featured);
    }

    // Tìm trong tiêu đề và tóm tắt, không phân biệt hoa thường; % và _ trong từ khóa được escape
    public static Specification<Article> keyword(String keyword) {
        if (TextUtils.trimToNull(keyword) == null) {
            return null;
        }
        String pattern = TextUtils.likePattern(keyword);
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("title")), pattern, ESCAPE),
                cb.like(cb.lower(root.get("summary")), pattern, ESCAPE));
    }
}
