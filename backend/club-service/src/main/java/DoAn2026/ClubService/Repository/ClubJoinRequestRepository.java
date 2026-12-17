package DoAn2026.ClubService.Repository;

import DoAn2026.ClubService.Entity.ClubJoinRequest;
import DoAn2026.ClubService.Enums.JoinRequestStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ClubJoinRequestRepository extends JpaRepository<ClubJoinRequest, Long> {

    Optional<ClubJoinRequest> findByIdAndClubId(Long id, String clubId);

    Optional<ClubJoinRequest> findByClubIdAndUserIdAndStatus(String clubId, String userId, JoinRequestStatus status);

    boolean existsByClubIdAndUserIdAndStatus(String clubId, String userId, JoinRequestStatus status);

    // Chờ lâu nhất trước
    Page<ClubJoinRequest> findByClubIdAndStatusOrderByCreatedAtAscIdAsc(String clubId, JoinRequestStatus status,
                                                                        Pageable pageable);

    List<ClubJoinRequest> findByClubIdAndStatusOrderByCreatedAtAscIdAsc(String clubId, JoinRequestStatus status);

    // myStatus của cả một trang CLB trong một truy vấn
    @Query("SELECT r.clubId FROM ClubJoinRequest r WHERE r.userId = :userId AND r.clubId IN :clubIds "
            + "AND r.status = DoAn2026.ClubService.Enums.JoinRequestStatus.PENDING")
    List<String> findPendingClubIds(@Param("userId") String userId, @Param("clubIds") Collection<String> clubIds);

    @Modifying
    @Query("UPDATE ClubJoinRequest r SET r.status = DoAn2026.ClubService.Enums.JoinRequestStatus.CANCELLED "
            + "WHERE r.clubId = :clubId AND r.status = DoAn2026.ClubService.Enums.JoinRequestStatus.PENDING")
    int cancelAllPendingOfClub(@Param("clubId") String clubId);

    @Modifying
    @Query("UPDATE ClubJoinRequest r SET r.status = DoAn2026.ClubService.Enums.JoinRequestStatus.CANCELLED "
            + "WHERE r.userId = :userId AND r.status = DoAn2026.ClubService.Enums.JoinRequestStatus.PENDING")
    int cancelAllPendingOfUser(@Param("userId") String userId);
}
