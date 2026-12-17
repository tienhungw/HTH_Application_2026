package DoAn2026.SocialService.Entity;

import DoAn2026.Common.Entity.AuditableEntity;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.SocialService.Enums.ReportStatus;
import DoAn2026.SocialService.Enums.ReportType;
import DoAn2026.SocialService.Exception.SocialErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Phản hồi, khiếu nại, báo cáo của người dùng. targetSnapshot chụp lại đối tượng bị báo cáo lúc gửi
 * (ví dụ nội dung tin nhắn) để admin vẫn xem được khi đối tượng đã bị sửa hoặc thu hồi.
 */
@Entity
@Table(name = "reports")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Report extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reporter_id", nullable = false, updatable = false, length = 36)
    private String reporterId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20, updatable = false)
    private ReportType type;

    @Column(name = "target_id", length = 64, updatable = false)
    private String targetId;

    @Column(name = "title", nullable = false, length = 150)
    private String title;

    @Column(name = "content", nullable = false, length = 2000)
    private String content;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "attachments", nullable = false, columnDefinition = "jsonb")
    private List<String> attachments = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "target_snapshot", columnDefinition = "jsonb")
    private Map<String, Object> targetSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 15)
    private ReportStatus status;

    @Column(name = "admin_note", length = 1000)
    private String adminNote;

    @Column(name = "handled_by", length = 36)
    private String handledBy;

    @Column(name = "handled_at")
    private LocalDateTime handledAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    // RESOLVED, REJECTED là trạng thái cuối; IN_PROGRESS không quay về PENDING
    private static final Map<ReportStatus, Set<ReportStatus>> ALLOWED = Map.of(
            ReportStatus.PENDING, EnumSet.of(ReportStatus.IN_PROGRESS, ReportStatus.RESOLVED, ReportStatus.REJECTED),
            ReportStatus.IN_PROGRESS, EnumSet.of(ReportStatus.RESOLVED, ReportStatus.REJECTED),
            ReportStatus.RESOLVED, EnumSet.noneOf(ReportStatus.class),
            ReportStatus.REJECTED, EnumSet.noneOf(ReportStatus.class));

    public void changeStatus(ReportStatus to, String note, String adminId, LocalDateTime now) {
        if (!ALLOWED.get(status).contains(to)) {
            throw new AppException(SocialErrorCode.INVALID_REPORT_STATUS_TRANSITION);
        }
        this.status = to;
        this.adminNote = note;
        this.handledBy = adminId;
        // handled_at chỉ có khi đã kết thúc (ràng buộc ck_reports_handled)
        this.handledAt = (to == ReportStatus.RESOLVED || to == ReportStatus.REJECTED) ? now : null;
    }
}
