package DoAn2026.RunningService.Repository;

import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Enums.RunStatus;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;

/**
 * Lọc lịch sử chạy: from/to tùy chọn nên dựng điều kiện động thay vì "(:from is null or ...)"
 * (PostgreSQL không suy được kiểu của tham số null).
 */
public final class RunSpecifications {
    private RunSpecifications() {}

    public static Specification<Run> finishedOf(String userId, LocalDateTime from, LocalDateTime to) {
        return (root, query, cb) -> {
            var predicate = cb.and(cb.equal(root.get("userId"), userId),
                    cb.equal(root.get("status"), RunStatus.FINISHED));
            if (from != null) {
                predicate = cb.and(predicate, cb.greaterThanOrEqualTo(root.get("startedAt"), from));
            }
            if (to != null) {
                predicate = cb.and(predicate, cb.lessThanOrEqualTo(root.get("startedAt"), to));
            }
            return predicate;
        };
    }
}
