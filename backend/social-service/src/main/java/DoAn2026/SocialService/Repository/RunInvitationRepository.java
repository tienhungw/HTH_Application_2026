package DoAn2026.SocialService.Repository;

import DoAn2026.SocialService.Entity.RunInvitation;
import DoAn2026.SocialService.Enums.RunInvitationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface RunInvitationRepository extends JpaRepository<RunInvitation, Long> {

    Page<RunInvitation> findByInviteeIdOrderByCreatedAtDesc(String inviteeId, Pageable pageable);

    Page<RunInvitation> findByInviteeIdAndStatusOrderByCreatedAtDesc(String inviteeId, RunInvitationStatus status,
                                                                     Pageable pageable);

    Page<RunInvitation> findByInviterIdOrderByCreatedAtDesc(String inviterId, Pageable pageable);

    Page<RunInvitation> findByInviterIdAndStatusOrderByCreatedAtDesc(String inviterId, RunInvitationStatus status,
                                                                     Pageable pageable);

    boolean existsByInviterIdAndInviteeIdAndStatus(String inviterId, String inviteeId, RunInvitationStatus status);

    // Job định kỳ; responded_at phải có giá trị khi rời PENDING (ràng buộc ck_run_inv_responded)
    @Modifying
    @Query("UPDATE RunInvitation r SET r.status = DoAn2026.SocialService.Enums.RunInvitationStatus.EXPIRED, "
            + "r.respondedAt = :now WHERE r.status = DoAn2026.SocialService.Enums.RunInvitationStatus.PENDING "
            + "AND r.expiresAt <= :now")
    int expirePending(@Param("now") LocalDateTime now);

    // Hủy kết bạn hoặc tài khoản bị xóa: lời mời đang chờ giữa hai người không còn ý nghĩa
    @Modifying
    @Query("UPDATE RunInvitation r SET r.status = DoAn2026.SocialService.Enums.RunInvitationStatus.CANCELLED, "
            + "r.respondedAt = :now WHERE r.status = DoAn2026.SocialService.Enums.RunInvitationStatus.PENDING "
            + "AND ((r.inviterId = :a AND r.inviteeId = :b) OR (r.inviterId = :b AND r.inviteeId = :a))")
    int cancelPendingBetween(@Param("a") String a, @Param("b") String b, @Param("now") LocalDateTime now);

    @Modifying
    @Query("UPDATE RunInvitation r SET r.status = DoAn2026.SocialService.Enums.RunInvitationStatus.CANCELLED, "
            + "r.respondedAt = :now WHERE r.status = DoAn2026.SocialService.Enums.RunInvitationStatus.PENDING "
            + "AND (r.inviterId = :userId OR r.inviteeId = :userId)")
    int cancelAllPendingOf(@Param("userId") String userId, @Param("now") LocalDateTime now);
}
