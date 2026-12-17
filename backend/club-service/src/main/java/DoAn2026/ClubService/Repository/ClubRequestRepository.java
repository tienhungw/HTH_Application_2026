package DoAn2026.ClubService.Repository;

import DoAn2026.ClubService.Entity.ClubRequest;
import DoAn2026.ClubService.Enums.ClubRequestStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;


public interface ClubRequestRepository extends JpaRepository<ClubRequest, String>, JpaSpecificationExecutor<ClubRequest> {

    long countByRequesterIdAndStatus(String requesterId, ClubRequestStatus status);

    Page<ClubRequest> findByRequesterIdOrderByCreatedAtDesc(String requesterId, Pageable pageable);

    Page<ClubRequest> findByRequesterIdAndStatusOrderByCreatedAtDesc(String requesterId, ClubRequestStatus status,
                                                                     Pageable pageable);

    // Cùng biểu thức với ux_club_requests_pending_name (lower(btrim(name)))
    @Query(value = "SELECT EXISTS (SELECT 1 FROM club_requests WHERE status = 'PENDING' "
            + "AND lower(btrim(name)) = :nameKey)", nativeQuery = true)
    boolean existsPendingWithName(@Param("nameKey") String nameKey);

    // Tài khoản bị xóa: yêu cầu đang chờ không còn ai để làm Leader
    @Modifying
    @Query("UPDATE ClubRequest r SET r.status = DoAn2026.ClubService.Enums.ClubRequestStatus.CANCELLED "
            + "WHERE r.requesterId = :userId AND r.status = DoAn2026.ClubService.Enums.ClubRequestStatus.PENDING")
    int cancelAllPendingOf(@Param("userId") String userId);
}
