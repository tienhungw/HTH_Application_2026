package DoAn2026.ClubService.Entity;

import DoAn2026.Common.Enums.RunIntegrityStatus;
import DoAn2026.ClubService.Enums.EventRunReviewDecision;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
 * Buổi chạy đã được cộng vào một sự kiện (UNIQUE event_id, run_id: mỗi buổi chỉ cộng một lần).
 * Id sinh trong code vì bản ghi được INSERT ... ON CONFLICT DO NOTHING.
 */
@Entity
@Table(name = "club_event_runs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClubEventRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, updatable = false, length = 36)
    private String eventId;

    @Column(name = "run_id", nullable = false, updatable = false, length = 36)
    private String runId;

    @Column(name = "user_id", nullable = false, updatable = false, length = 36)
    private String userId;

    @Column(name = "distance_meters", nullable = false, updatable = false)
    private long distanceMeters;

    @Column(name = "duration_seconds", nullable = false, updatable = false)
    private long durationSeconds;

    // Chỉ có với FASTEST_TIME khi buổi chạy đủ quãng đường mục tiêu
    @Column(name = "estimated_seconds", updatable = false)
    private Integer estimatedSeconds;

    @Column(name = "started_at", nullable = false, updatable = false)
    private LocalDateTime startedAt;

    @Column(name = "ended_at", nullable = false, updatable = false)
    private LocalDateTime endedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // Trạng thái nghi gian lận theo Running (run.completed, run.integrity-flagged, run.integrity-reviewed)
    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "integrity_status", nullable = false, length = 20)
    private RunIntegrityStatus integrityStatus = RunIntegrityStatus.CLEAN;

    // Mã lý do, phân tách bằng dấu phẩy
    @Column(name = "integrity_reasons", length = 200)
    private String integrityReasons;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_decision", length = 12)
    private EventRunReviewDecision reviewDecision;

    @Column(name = "reviewed_by", length = 36)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "review_note", length = 500)
    private String reviewNote;

    // Được tính vào tiến độ và bảng xếp hạng: chưa bị admin kết luận gian lận và chưa bị leader loại
    public boolean isCounted() {
        return integrityStatus.isCountedInRankings() && reviewDecision != EventRunReviewDecision.DISQUALIFY;
    }

    // Hiện cờ trên bảng xếp hạng: đang SUSPECTED và leader chưa xem xét trong sự kiện này
    public boolean isFlagged() {
        return integrityStatus == RunIntegrityStatus.SUSPECTED && reviewDecision == null;
    }

    public java.util.List<String> integrityReasonList() {
        return integrityReasons == null || integrityReasons.isBlank() ? java.util.List.of()
                : java.util.List.of(integrityReasons.split(","));
    }
}
