package DoAn2026.ClubService.Repository;

import DoAn2026.ClubService.Entity.ClubInvitation;
import DoAn2026.ClubService.Enums.InvitationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ClubInvitationRepository extends JpaRepository<ClubInvitation, Long>,
        JpaSpecificationExecutor<ClubInvitation> {

    Optional<ClubInvitation> findByIdAndClubId(Long id, String clubId);

    Optional<ClubInvitation> findByClubIdAndInviteeIdAndStatus(String clubId, String inviteeId, InvitationStatus status);

    long countByClubIdAndStatus(String clubId, InvitationStatus status);

    // myStatus của cả một trang CLB: chỉ lời mời còn hạn
    @Query("SELECT i.clubId FROM ClubInvitation i WHERE i.inviteeId = :userId AND i.clubId IN :clubIds "
            + "AND i.status = DoAn2026.ClubService.Enums.InvitationStatus.PENDING AND i.expiresAt > :now")
    List<String> findPendingClubIds(@Param("userId") String userId, @Param("clubIds") Collection<String> clubIds,
                                  @Param("now") LocalDateTime now);

    // Job mỗi giờ: một câu UPDATE thay vì tải từng lời mời
    @Modifying
    @Query("UPDATE ClubInvitation i SET i.status = DoAn2026.ClubService.Enums.InvitationStatus.EXPIRED, "
            + "i.respondedAt = :now WHERE i.status = DoAn2026.ClubService.Enums.InvitationStatus.PENDING "
            + "AND i.expiresAt <= :now")
    int expireOverdue(@Param("now") LocalDateTime now);

    @Modifying
    @Query("UPDATE ClubInvitation i SET i.status = DoAn2026.ClubService.Enums.InvitationStatus.REVOKED, "
            + "i.respondedAt = :now WHERE i.clubId = :clubId "
            + "AND i.status = DoAn2026.ClubService.Enums.InvitationStatus.PENDING")
    int revokeAllPendingOfClub(@Param("clubId") String clubId, @Param("now") LocalDateTime now);

    // Tài khoản bị xóa: thu hồi lời mời người đó gửi đi và lời mời người đó đang nhận
    @Modifying
    @Query("UPDATE ClubInvitation i SET i.status = DoAn2026.ClubService.Enums.InvitationStatus.REVOKED, "
            + "i.respondedAt = :now WHERE (i.inviterId = :userId OR i.inviteeId = :userId) "
            + "AND i.status = DoAn2026.ClubService.Enums.InvitationStatus.PENDING")
    int revokeAllPendingOfUser(@Param("userId") String userId, @Param("now") LocalDateTime now);
}
