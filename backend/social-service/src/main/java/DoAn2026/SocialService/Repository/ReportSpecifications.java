package DoAn2026.SocialService.Repository;

import DoAn2026.Common.Utils.TextUtils;
import DoAn2026.SocialService.Entity.Report;
import DoAn2026.SocialService.Enums.ReportStatus;
import DoAn2026.SocialService.Enums.ReportType;
import jakarta.persistence.criteria.Expression;
import org.springframework.data.jpa.domain.Specification;

/**
 * Điều kiện lọc báo cáo cho admin. Tham số null thì bỏ điều kiện đó (Specification.where bỏ qua null).
 */
public final class ReportSpecifications {
    private ReportSpecifications() {}

    private static final char ESCAPE = '\\';

    public static Specification<Report> type(ReportType type) {
        return type == null ? null : (root, query, cb) -> cb.equal(root.get("type"), type);
    }

    public static Specification<Report> status(ReportStatus status) {
        return status == null ? null : (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Report> titleKeyword(String keyword) {
        if (TextUtils.trimToNull(keyword) == null) {
            return null;
        }
        String pattern = TextUtils.likePattern(keyword);
        return (root, query, cb) -> cb.like(cb.lower(root.get("title")), pattern, ESCAPE);
    }

    /**
     * Báo cáo chưa xử lý xong (PENDING, IN_PROGRESS) lên trước, rồi chờ lâu nhất trước. Sort của Pageable
     * không diễn đạt được CASE nên đặt ORDER BY ở đây; bỏ qua với câu đếm (count không có ORDER BY).
     */
    public static Specification<Report> openFirstOldestFirst() {
        return (root, query, cb) -> {
            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                Expression<Integer> rank = cb.<Integer>selectCase()
                        .when(root.get("status").in(ReportStatus.PENDING, ReportStatus.IN_PROGRESS), 0)
                        .otherwise(1);
                query.orderBy(cb.asc(rank), cb.asc(root.get("createdAt")), cb.asc(root.get("id")));
            }
            return null;
        };
    }
}
