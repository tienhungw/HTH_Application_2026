package DoAn2026.ClubService.Repository;

import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubEvent;
import DoAn2026.ClubService.Entity.ClubEventParticipant;
import DoAn2026.ClubService.Entity.ClubMember;
import DoAn2026.ClubService.Enums.ClubEventPhase;
import DoAn2026.ClubService.Enums.ClubEventStatus;
import DoAn2026.ClubService.Enums.ClubEventType;
import DoAn2026.ClubService.Enums.ClubPermission;
import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Enums.ClubStatus;
import DoAn2026.ClubService.Enums.ClubVisibility;
import DoAn2026.Common.Utils.TextUtils;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Điều kiện lọc danh sách sự kiện của một CLB. Tham số null thì bỏ điều kiện đó (Specification.where bỏ qua null).
 */
public final class ClubEventSpecifications {
    private ClubEventSpecifications() {}

    public static Specification<ClubEvent> club(String clubId) {
        return (root, query, cb) -> cb.equal(root.get("clubId"), clubId);
    }

    /**
     * Ai cũng thấy sự kiện đã đăng hoặc đã hủy; có EVENT_MANAGE_ANY (Leader) thấy tất cả để duyệt; có EVENT_MANAGE_OWN
     * (Collaborator) thấy thêm sự kiện mình tạo (đang chờ, bị từ chối...). Bản truy vấn của
     * ClubPermissionService.canViewEvent: sửa một chỗ thì sửa cả chỗ kia.
     */
    public static Specification<ClubEvent> visibleTo(ClubRole role, String viewerId) {
        if (role.has(ClubPermission.EVENT_MANAGE_ANY)) {
            return null;
        }
        return (root, query, cb) -> {
            var publicStatuses = root.get("status").in(ClubEventStatus.PUBLISHED, ClubEventStatus.CANCELLED);
            return role.has(ClubPermission.EVENT_MANAGE_OWN)
                    ? cb.or(publicStatuses, cb.equal(root.get("creatorId"), viewerId))
                    : publicStatuses;
        };
    }

    /**
     * Khám phá sự kiện (trang chủ "Xem tất cả"): chỉ sự kiện đã đăng, của CLB đang hoạt động mà CLB công khai hoặc
     * người xem là thành viên. Sự kiện của CLB riêng tư mình không ở trong thì không lộ ra.
     */
    public static Specification<ClubEvent> browsableBy(String viewerId) {
        return (root, query, cb) -> {
            var clubs = query.subquery(String.class);
            var c = clubs.from(Club.class);
            var membership = query.subquery(Integer.class);
            var m = membership.from(ClubMember.class);
            membership.select(cb.literal(1))
                    .where(cb.equal(m.get("clubId"), c.get("id")), cb.equal(m.get("userId"), viewerId));
            clubs.select(c.get("id")).where(cb.equal(c.get("status"), ClubStatus.ACTIVE),
                    cb.or(cb.equal(c.get("visibility"), ClubVisibility.PUBLIC), cb.exists(membership)));
            return cb.and(cb.equal(root.get("status"), ClubEventStatus.PUBLISHED), root.get("clubId").in(clubs));
        };
    }

    // joined = true: sự kiện mình đã tham gia; false: chưa tham gia; null: bỏ điều kiện
    public static Specification<ClubEvent> joinedBy(Boolean joined, String viewerId) {
        if (joined == null) {
            return null;
        }
        return (root, query, cb) -> {
            var participant = query.subquery(Integer.class);
            var p = participant.from(ClubEventParticipant.class);
            participant.select(cb.literal(1))
                    .where(cb.equal(p.get("eventId"), root.get("id")), cb.equal(p.get("userId"), viewerId));
            return Boolean.TRUE.equals(joined) ? cb.exists(participant) : cb.not(cb.exists(participant));
        };
    }

    /** Sự kiện diễn ra (giao nhau) trong khoảng [from, to], tính trọn ngày to. Đầu nào null thì bỏ đầu đó. */
    public static Specification<ClubEvent> overlaps(LocalDate from, LocalDate to) {
        if (from == null && to == null) {
            return null;
        }
        return (root, query, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (from != null) {
                conditions.add(cb.greaterThanOrEqualTo(root.get("endAt"), from.atStartOfDay()));
            }
            if (to != null) {
                conditions.add(cb.lessThan(root.get("startAt"), to.plusDays(1).atStartOfDay()));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }

    // Admin lọc theo CLB (tùy chọn)
    public static Specification<ClubEvent> clubOptional(String clubId) {
        return clubId == null ? null : club(clubId);
    }

    public static Specification<ClubEvent> nameKeyword(String keyword) {
        if (TextUtils.trimToNull(keyword) == null) {
            return null;
        }
        String pattern = TextUtils.likePattern(keyword);
        return (root, query, cb) -> cb.like(cb.lower(root.get("name")), pattern, '\\');
    }

    public static Specification<ClubEvent> status(ClubEventStatus status) {
        return status == null ? null : (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<ClubEvent> type(ClubEventType type) {
        return type == null ? null : (root, query, cb) -> cb.equal(root.get("type"), type);
    }

    // Giai đoạn chỉ có nghĩa với sự kiện đã đăng (sự kiện chờ duyệt, bị hủy không "đang diễn ra")
    public static Specification<ClubEvent> phase(ClubEventPhase phase, LocalDateTime now) {
        if (phase == null) {
            return null;
        }
        return (root, query, cb) -> {
            var published = cb.equal(root.get("status"), ClubEventStatus.PUBLISHED);
            return switch (phase) {
                case UPCOMING -> cb.and(published, cb.greaterThan(root.get("startAt"), now));
                case ONGOING -> cb.and(published, cb.lessThanOrEqualTo(root.get("startAt"), now),
                        cb.greaterThan(root.get("endAt"), now));
                case ENDED -> cb.and(published, cb.lessThanOrEqualTo(root.get("endAt"), now));
            };
        };
    }

    /**
     * Đang diễn ra -> sắp diễn ra -> đã kết thúc, trong nhóm theo giờ bắt đầu. Sort của Pageable không diễn đạt được
     * CASE nên đặt ORDER BY ở đây; bỏ qua với câu đếm (count không có ORDER BY).
     */
    public static Specification<ClubEvent> phaseOrder(LocalDateTime now) {
        return (root, query, cb) -> {
            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                Expression<Integer> group = cb.<Integer>selectCase()
                        .when(cb.and(cb.lessThanOrEqualTo(root.get("startAt"), now), cb.greaterThan(root.get("endAt"), now)), 0)
                        .when(cb.greaterThan(root.get("startAt"), now), 1)
                        .otherwise(2);
                query.orderBy(cb.asc(group), cb.asc(root.get("startAt")), cb.asc(root.get("id")));
            }
            return null;
        };
    }
}
