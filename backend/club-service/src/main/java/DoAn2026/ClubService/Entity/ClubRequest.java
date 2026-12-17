package DoAn2026.ClubService.Entity;

import DoAn2026.ClubService.Enums.ClubRequestStatus;
import DoAn2026.ClubService.Enums.ClubVisibility;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.Common.Entity.AuditableEntity;
import DoAn2026.Common.Exception.AppException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import org.hibernate.annotations.UuidGenerator;

/**
 * Người dùng xin lập CLB; admin duyệt thì CLB mới được tạo và người gửi thành Leader.
 */
@Entity
@Table(name = "club_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClubRequest extends AuditableEntity {

    @Id
    @UuidGenerator
    @Column(length = 36)
    private String id;

    @Column(name = "requester_id", nullable = false, updatable = false, length = 36)
    private String requesterId;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "description", nullable = false, length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false, length = 10)
    private ClubVisibility visibility;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Column(name = "avatar_public_id", length = 255)
    private String avatarPublicId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private ClubRequestStatus status;

    @Column(name = "reject_reason", length = 500)
    private String rejectReason;

    @Column(name = "reviewed_by", length = 36)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "club_id", length = 36)
    private String clubId;

    // Cộng tác viên người gửi chọn (tối đa 5 id, cách nhau dấu phẩy); duyệt xong thì mỗi người nhận lời mời
    @Column(name = "collaborator_ids", length = 200)
    private String collaboratorIds;

    public java.util.List<String> collaboratorIdList() {
        return collaboratorIds == null || collaboratorIds.isBlank() ? java.util.List.of()
                : java.util.Arrays.stream(collaboratorIds.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public boolean isPending() {
        return status == ClubRequestStatus.PENDING;
    }

    public void approve(String adminId, String createdClubId, LocalDateTime now) {
        requirePending();
        this.status = ClubRequestStatus.APPROVED;
        this.reviewedBy = adminId;
        this.reviewedAt = now;
        this.clubId = createdClubId;
    }

    public void reject(String adminId, String reason, LocalDateTime now) {
        requirePending();
        this.status = ClubRequestStatus.REJECTED;
        this.reviewedBy = adminId;
        this.reviewedAt = now;
        this.rejectReason = reason;
    }

    // Người gửi tự hủy (hoặc tài khoản bị xóa): không có người duyệt (ràng buộc ck_club_requests_reviewed)
    public void cancel() {
        requirePending();
        this.status = ClubRequestStatus.CANCELLED;
    }

    private void requirePending() {
        if (!isPending()) {
            throw new AppException(ClubErrorCode.CLUB_REQUEST_NOT_PENDING);
        }
    }
}
