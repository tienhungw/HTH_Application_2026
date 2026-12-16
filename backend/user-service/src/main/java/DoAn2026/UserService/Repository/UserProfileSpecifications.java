package DoAn2026.UserService.Repository;

import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.Common.Utils.ContactUtils;
import DoAn2026.UserService.Entity.UserProfile;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Điều kiện lọc cho danh sách người dùng của admin; điều kiện null thì bỏ qua.
 */
public final class UserProfileSpecifications {
    private UserProfileSpecifications() {}

    private static final char ESCAPE = '\\';

    /**
     * Tìm không phân biệt hoa thường trong tên, email, sdt. Ký tự % và _ trong từ khóa được escape
     * để người dùng gõ "a_b" không khớp mọi chuỗi kiểu "aXb".
     */
    public static Specification<UserProfile> keyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String trimmed = keyword.trim();
        String pattern = "%" + escapeLike(trimmed.toLowerCase(Locale.ROOT)) + "%";
        // Admin hay gõ số dạng 09xx trong khi database lưu +849xx
        String normalizedPhone = ContactUtils.normalizePhone(trimmed.replaceAll("\\s", ""));
        String phonePattern = "%" + escapeLike(normalizedPhone) + "%";
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.like(cb.lower(root.get("displayName")), pattern, ESCAPE));
            predicates.add(cb.like(cb.lower(root.get("email")), pattern, ESCAPE));
            predicates.add(cb.like(root.get("phoneNumber"), pattern, ESCAPE));
            predicates.add(cb.like(root.get("phoneNumber"), phonePattern, ESCAPE));
            return cb.or(predicates.toArray(Predicate[]::new));
        };
    }

    public static Specification<UserProfile> status(AccountStatus status) {
        return status == null ? null : (root, query, cb) -> cb.equal(root.get("accountStatus"), status);
    }

    public static Specification<UserProfile> onboardingCompleted(Boolean completed) {
        if (completed == null) {
            return null;
        }
        return (root, query, cb) -> completed
                ? cb.isNotNull(root.get("onboardingCompletedAt"))
                : cb.isNull(root.get("onboardingCompletedAt"));
    }

    static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
