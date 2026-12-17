package DoAn2026.SocialService.Entity;

import DoAn2026.Common.Exception.AppException;
import DoAn2026.SocialService.Enums.RunInvitationStatus;
import DoAn2026.SocialService.Exception.SocialErrorCode;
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
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Lời mời chạy cùng. Chỉ là lời mời kèm thông báo: hai người vẫn chạy hai buổi riêng.
 */
@Entity
@Table(name = "run_invitations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RunInvitation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "inviter_id", nullable = false, updatable = false, length = 36)
    private String inviterId;

    @Column(name = "invitee_id", nullable = false, updatable = false, length = 36)
    private String inviteeId;

    @Column(name = "message", length = 200)
    private String message;

    // Tuyến người mời chọn (tùy chọn): id của route-service, cự ly, đường đi (Google encoded polyline)
    @Column(name = "route_id", length = 36)
    private String routeId;

    @Column(name = "route_distance_m")
    private Integer routeDistanceMeters;

    @Column(name = "route_polyline", columnDefinition = "text")
    private String routePolyline;

    @Column(name = "scheduled_at")
    private LocalDateTime scheduledAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private RunInvitationStatus status;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public boolean isPending() {
        return status == RunInvitationStatus.PENDING;
    }

    public boolean isExpiredAt(LocalDateTime now) {
        return !expiresAt.isAfter(now);
    }

    public void accept(LocalDateTime now) {
        respond(RunInvitationStatus.ACCEPTED, now);
    }

    public void decline(LocalDateTime now) {
        respond(RunInvitationStatus.DECLINED, now);
    }

    public void cancel(LocalDateTime now) {
        respond(RunInvitationStatus.CANCELLED, now);
    }

    public void expire(LocalDateTime now) {
        respond(RunInvitationStatus.EXPIRED, now);
    }

    private void respond(RunInvitationStatus to, LocalDateTime now) {
        if (!isPending()) {
            throw new AppException(SocialErrorCode.RUN_INVITATION_NOT_PENDING);
        }
        this.status = to;
        this.respondedAt = now;
    }
}
