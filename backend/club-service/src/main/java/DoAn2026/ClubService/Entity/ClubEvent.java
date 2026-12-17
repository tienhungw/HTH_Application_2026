package DoAn2026.ClubService.Entity;

import DoAn2026.ClubService.Enums.ClubEventPhase;
import DoAn2026.ClubService.Enums.ClubEventStatus;
import DoAn2026.ClubService.Enums.ClubEventType;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.Common.Entity.AuditableEntity;
import DoAn2026.Common.Exception.AppException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import org.hibernate.annotations.UuidGenerator;

/**
 * Sự kiện của CLB. participantCount chỉ đổi bằng câu UPDATE cộng dồn trong ClubEventRepository
 * (không đọc-cộng-ghi trong Java), nên Hibernate không ghi đè cột này khi flush entity.
 */
@Entity
@Table(name = "club_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClubEvent extends AuditableEntity {

    @Id
    @UuidGenerator
    @Column(length = 36)
    private String id;

    @Column(name = "club_id", nullable = false, updatable = false, length = 36)
    private String clubId;

    @Column(name = "creator_id", nullable = false, updatable = false, length = 36)
    private String creatorId;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "description", nullable = false, length = 2000)
    private String description;

    @Column(name = "cover_url", length = 500)
    private String coverUrl;

    @Column(name = "cover_public_id", length = 255)
    private String coverPublicId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private ClubEventType type;

    @Column(name = "target_distance_meters")
    private Integer targetDistanceMeters;

    @Column(name = "start_at", nullable = false)
    private LocalDateTime startAt;

    @Column(name = "end_at", nullable = false)
    private LocalDateTime endAt;

    @Column(name = "max_participants")
    private Integer maxParticipants;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ClubEventStatus status;

    @Column(name = "participant_count", nullable = false, updatable = false)
    private int participantCount;

    @Column(name = "reviewed_by", length = 36)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "status_reason", length = 500)
    private String statusReason;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    // Đang tạm dừng từ lúc này (null = không tạm dừng): không tính buổi chạy, không cho tham gia mới
    @Column(name = "paused_at")
    private LocalDateTime pausedAt;

    // Leader duyệt trong lúc người tạo đang sửa: người lưu sau bị từ chối thay vì ghi đè
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    // Tính từ thời gian nên không cần job chuyển "đang diễn ra" / "đã kết thúc"
    public ClubEventPhase phase(LocalDateTime now) {
        if (now.isBefore(startAt)) {
            return ClubEventPhase.UPCOMING;
        }
        return now.isBefore(endAt) ? ClubEventPhase.ONGOING : ClubEventPhase.ENDED;
    }

    public boolean isPending() {
        return status == ClubEventStatus.PENDING_APPROVAL;
    }

    public boolean isPublished() {
        return status == ClubEventStatus.PUBLISHED;
    }

    // Chờ duyệt mà đã tới giờ bắt đầu: Leader không duyệt kịp, không còn ý nghĩa để duyệt nữa
    public boolean isOverduePending(LocalDateTime now) {
        return isPending() && !now.isBefore(startAt);
    }

    public boolean isJoinable(LocalDateTime now) {
        return isPublished() && !isPaused() && now.isBefore(endAt);
    }

    public boolean isPaused() {
        return pausedAt != null;
    }

    // Chỉ sự kiện đã đăng, chưa kết thúc, chưa tạm dừng
    public void pause(LocalDateTime now) {
        if (!isPublished() || isPaused() || !now.isBefore(endAt)) {
            throw new AppException(ClubErrorCode.EVENT_NOT_PAUSABLE);
        }
        this.pausedAt = now;
    }

    public void resume(LocalDateTime now) {
        if (!isPublished() || !isPaused() || !now.isBefore(endAt)) {
            throw new AppException(ClubErrorCode.EVENT_NOT_PAUSED);
        }
        this.pausedAt = null;
    }

    /**
     * Đã qua startAt thì chuyển EXPIRED rồi báo lỗi; nơi gọi phải commit việc chuyển trạng thái này
     * trước khi trả lỗi (xem ClubEventServiceImpl.approve).
     */
    public void approve(String leaderId, LocalDateTime now) {
        if (!isPending()) {
            throw new AppException(ClubErrorCode.EVENT_NOT_PENDING);
        }
        if (isOverduePending(now)) {
            expire();
            throw new AppException(ClubErrorCode.EVENT_NOT_PENDING);
        }
        this.status = ClubEventStatus.PUBLISHED;
        this.reviewedBy = leaderId;
        this.reviewedAt = now;
        this.publishedAt = now;
    }

    public void reject(String leaderId, String reason, LocalDateTime now) {
        if (!isPending()) {
            throw new AppException(ClubErrorCode.EVENT_NOT_PENDING);
        }
        this.status = ClubEventStatus.REJECTED;
        this.reviewedBy = leaderId;
        this.reviewedAt = now;
        this.statusReason = reason;
    }

    // Chỉ hủy được sự kiện chờ duyệt hoặc đã đăng mà chưa kết thúc; publishedAt giữ lại để biết từng được đăng
    public void cancel(String actorId, String reason, LocalDateTime now) {
        boolean cancellable = isPending() || (isPublished() && now.isBefore(endAt));
        if (!cancellable) {
            throw new AppException(ClubErrorCode.EVENT_NOT_CANCELLABLE);
        }
        this.status = ClubEventStatus.CANCELLED;
        this.statusReason = reason;
        if (reviewedBy == null) {
            this.reviewedBy = actorId;
            this.reviewedAt = now;
        }
    }

    public void expire() {
        if (isPending()) {
            this.status = ClubEventStatus.EXPIRED;
        }
    }
}
