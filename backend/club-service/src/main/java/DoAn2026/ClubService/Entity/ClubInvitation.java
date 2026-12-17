package DoAn2026.ClubService.Entity;

import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Enums.InvitationStatus;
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
 * Thành viên mời bạn bè vào CLB; người được mời đồng ý là vào luôn, kể cả CLB riêng tư.
 */
@Entity
@Table(name = "club_invitations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClubInvitation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "club_id", nullable = false, updatable = false, length = 36)
    private String clubId;

    @Column(name = "inviter_id", nullable = false, updatable = false, length = 36)
    private String inviterId;

    @Column(name = "invitee_id", nullable = false, updatable = false, length = 36)
    private String inviteeId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private InvitationStatus status;

    // Vai trò khi chấp nhận: MEMBER (lời mời thường) hoặc COLLABORATOR (được chọn lúc gửi yêu cầu tạo CLB)
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, updatable = false, length = 15)
    @Builder.Default
    private ClubRole role = ClubRole.MEMBER;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private LocalDateTime expiresAt;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public boolean isPending() {
        return status == InvitationStatus.PENDING;
    }

    public boolean isExpired(LocalDateTime now) {
        return !now.isBefore(expiresAt);
    }

    // Quá hạn mà job chưa quét vẫn hiển thị EXPIRED (không ghi database khi chỉ đọc)
    public InvitationStatus effectiveStatus(LocalDateTime now) {
        return isPending() && isExpired(now) ? InvitationStatus.EXPIRED : status;
    }

    public void accept(LocalDateTime now) {
        close(InvitationStatus.ACCEPTED, now);
    }

    public void decline(LocalDateTime now) {
        close(InvitationStatus.DECLINED, now);
    }

    public void revoke(LocalDateTime now) {
        close(InvitationStatus.REVOKED, now);
    }

    public void expire(LocalDateTime now) {
        close(InvitationStatus.EXPIRED, now);
    }

    private void close(InvitationStatus to, LocalDateTime now) {
        if (!isPending()) {
            throw new AppException(ClubErrorCode.INVITATION_NOT_PENDING);
        }
        this.status = to;
        this.respondedAt = now;
    }
}
