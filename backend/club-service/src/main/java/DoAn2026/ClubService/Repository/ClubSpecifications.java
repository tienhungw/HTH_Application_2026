package DoAn2026.ClubService.Repository;

import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubInvitation;
import DoAn2026.ClubService.Entity.ClubRequest;
import DoAn2026.ClubService.Enums.ClubRequestStatus;
import DoAn2026.ClubService.Enums.ClubStatus;
import DoAn2026.ClubService.Enums.ClubVisibility;
import DoAn2026.ClubService.Enums.InvitationStatus;
import DoAn2026.Common.Utils.TextUtils;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import DoAn2026.ClubService.Entity.ClubMember;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;

/**
 * Điều kiện lọc cho tìm kiếm CLB, danh sách yêu cầu của admin và danh sách lời mời.
 * Tham số null thì bỏ điều kiện đó (Specification.where bỏ qua null).
 */
public final class ClubSpecifications {
    private ClubSpecifications() {}

    private static final char ESCAPE = '\\';

    // ---------- CLB ----------

    public static Specification<Club> clubStatus(ClubStatus status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    // Admin: không chọn trạng thái thì mọi CLB trừ CLB đã xóa; chọn DELETED mới thấy CLB đã xóa
    public static Specification<Club> adminStatus(ClubStatus status) {
        return status == null
                ? (root, query, cb) -> cb.notEqual(root.get("status"), ClubStatus.DELETED)
                : clubStatus(status);
    }

    public static Specification<Club> visibility(ClubVisibility visibility) {
        return visibility == null ? null : (root, query, cb) -> cb.equal(root.get("visibility"), visibility);
    }

    public static Specification<Club> minMembers(Integer min) {
        return min == null ? null : (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("memberCount"), min);
    }

    public static Specification<Club> maxMembers(Integer max) {
        return max == null ? null : (root, query, cb) -> cb.lessThanOrEqualTo(root.get("memberCount"), max);
    }

    // Tìm trong tên và mã CLB (người dùng hay gõ CLB0001), không phân biệt hoa thường
    public static Specification<Club> clubKeyword(String keyword) {
        if (TextUtils.trimToNull(keyword) == null) {
            return null;
        }
        String pattern = TextUtils.likePattern(keyword);
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("name")), pattern, ESCAPE),
                cb.like(cb.lower(root.get("clubCode")), pattern, ESCAPE));
    }

    /**
     * joined = true: chỉ CLB userId là thành viên; false: chỉ CLB chưa tham gia; null: không lọc.
     * Dùng EXISTS trên club_members để phân trang đúng ở database (không lọc sau khi đã cắt trang).
     */
    public static Specification<Club> membership(String userId, Boolean joined) {
        if (joined == null || userId == null) {
            return null;
        }
        return (root, query, cb) -> {
            Subquery<Long> sub = query.subquery(Long.class);
            Root<ClubMember> m = sub.from(ClubMember.class);
            sub.select(cb.literal(1L)).where(cb.equal(m.get("clubId"), root.get("id")), cb.equal(m.get("userId"), userId));
            return joined ? cb.exists(sub) : cb.not(cb.exists(sub));
        };
    }

    // ---------- Yêu cầu tạo CLB ----------

    public static Specification<ClubRequest> requestStatus(ClubRequestStatus status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<ClubRequest> requestKeyword(String keyword) {
        if (TextUtils.trimToNull(keyword) == null) {
            return null;
        }
        String pattern = TextUtils.likePattern(keyword);
        return (root, query, cb) -> cb.like(cb.lower(root.get("name")), pattern, ESCAPE);
    }

    // ---------- Lời mời ----------

    public static Specification<ClubInvitation> invitee(String inviteeId) {
        return (root, query, cb) -> cb.equal(root.get("inviteeId"), inviteeId);
    }

    public static Specification<ClubInvitation> invitationClub(String clubId) {
        return (root, query, cb) -> cb.equal(root.get("clubId"), clubId);
    }

    /**
     * Lọc theo trạng thái hiển thị: lời mời PENDING đã quá hạn mà job chưa quét được tính là EXPIRED,
     * để người dùng không thấy lời mời không còn chấp nhận được trong danh sách "đang chờ".
     */
    public static Specification<ClubInvitation> effectiveStatus(InvitationStatus status, LocalDateTime now) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case PENDING -> (root, query, cb) -> cb.and(
                    cb.equal(root.get("status"), InvitationStatus.PENDING),
                    cb.greaterThan(root.get("expiresAt"), now));
            case EXPIRED -> (root, query, cb) -> cb.or(
                    cb.equal(root.get("status"), InvitationStatus.EXPIRED),
                    cb.and(cb.equal(root.get("status"), InvitationStatus.PENDING),
                            cb.lessThanOrEqualTo(root.get("expiresAt"), now)));
            default -> (root, query, cb) -> cb.equal(root.get("status"), status);
        };
    }
}
