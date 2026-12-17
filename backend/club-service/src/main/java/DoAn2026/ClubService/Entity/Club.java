package DoAn2026.ClubService.Entity;

import DoAn2026.ClubService.Enums.ClubStatus;
import DoAn2026.ClubService.Enums.ClubVisibility;
import DoAn2026.Common.Entity.AuditableEntity;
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
 * Câu lạc bộ. memberCount chỉ đổi bằng câu UPDATE cộng dồn trong ClubRepository (không đọc-cộng-ghi trong Java),
 * nên Hibernate không được ghi đè cột này khi flush entity (updatable = false).
 */
@Entity
@Table(name = "clubs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Club extends AuditableEntity {

    @Id
    @UuidGenerator
    @Column(length = 36)
    private String id;

    @Column(name = "club_code", nullable = false, length = 10, updatable = false)
    private String clubCode;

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
    private ClubStatus status;

    @Column(name = "member_count", nullable = false, updatable = false)
    private int memberCount;

    @Column(name = "published_event_count", nullable = false, updatable = false)
    private int publishedEventCount;

    @Column(name = "source_request_id", nullable = false, updatable = false, length = 36)
    private String sourceRequestId;

    @Column(name = "founded_at", nullable = false, updatable = false)
    private LocalDateTime foundedAt;

    @Column(name = "status_reason", length = 500)
    private String statusReason;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    // Hai người sửa cùng lúc: người lưu sau bị từ chối thay vì ghi đè
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    public boolean isActive() {
        return status == ClubStatus.ACTIVE;
    }

    public boolean isDeleted() {
        return status == ClubStatus.DELETED;
    }

    // Xóa mềm: giữ dòng thành viên để lịch sử sự kiện còn hiển thị; tên được giải phóng (ux_clubs_alive_name)
    public void markDeleted(LocalDateTime now, String reason) {
        this.status = ClubStatus.DELETED;
        this.deletedAt = now;
        this.statusReason = reason;
    }
}
