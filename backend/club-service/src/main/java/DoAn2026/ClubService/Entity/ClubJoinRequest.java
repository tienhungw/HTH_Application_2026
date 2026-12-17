package DoAn2026.ClubService.Entity;

import DoAn2026.ClubService.Enums.JoinRequestStatus;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.Common.Exception.AppException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Yêu cầu vào CLB riêng tư, Collaborator trở lên duyệt.
 */
@Entity
@Table(name = "club_join_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClubJoinRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "club_id", nullable = false, updatable = false, length = 36)
    private String clubId;

    @Column(name = "user_id", nullable = false, updatable = false, length = 36)
    private String userId;

    @Column(name = "message", length = 300, updatable = false)
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private JoinRequestStatus status;

    @Column(name = "reviewed_by", length = 36)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public boolean isPending() {
        return status == JoinRequestStatus.PENDING;
    }

    public void approve(String reviewerId, LocalDateTime now) {
        review(JoinRequestStatus.APPROVED, reviewerId, now);
    }

    public void reject(String reviewerId, LocalDateTime now) {
        review(JoinRequestStatus.REJECTED, reviewerId, now);
    }

    // Người gửi tự hủy, hoặc hệ thống hủy (chấp nhận lời mời, CLB bị xóa): không có người duyệt
    public void cancel() {
        requirePending();
        this.status = JoinRequestStatus.CANCELLED;
    }

    private void review(JoinRequestStatus to, String reviewerId, LocalDateTime now) {
        requirePending();
        this.status = to;
        this.reviewedBy = reviewerId;
        this.reviewedAt = now;
    }

    // Đã xử lý thì coi như không còn yêu cầu nào để duyệt
    private void requirePending() {
        if (!isPending()) {
            throw new AppException(ClubErrorCode.JOIN_REQUEST_NOT_FOUND);
        }
    }
}
