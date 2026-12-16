package DoAn2026.UserService.Repository;

import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.UserService.Entity.UserProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.lang.Nullable;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserProfileRepository extends JpaRepository<UserProfile, String>, JpaSpecificationExecutor<UserProfile> {

    // Tải hồ sơ kèm sức khỏe và bệnh lý trong một câu truy vấn (tránh N+1)
    @EntityGraph(attributePaths = {"healthProfile", "healthProfile.conditions", "healthProfile.conditions.condition"})
    Optional<UserProfile> findWithHealthByUserId(String userId);

    /**
     * Phía nghịch của @OneToOne (healthProfile) không lazy được nếu không bật bytecode enhancement:
     * mỗi hồ sơ tải lên sẽ kéo theo một câu SELECT health_profiles. Join sẵn để danh sách admin
     * không bị N+1.
     */
    @Override
    @EntityGraph(attributePaths = {"healthProfile"})
    Page<UserProfile> findAll(@Nullable Specification<UserProfile> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"healthProfile"})
    List<UserProfile> findByUserIdIn(Collection<String> ids);

    // Tăng trực tiếp trong database để nhiều event run.completed tới cùng lúc không làm mất cập nhật
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE UserProfile p SET p.totalDistanceM = p.totalDistanceM + :distance, p.totalRuns = p.totalRuns + 1 "
            + "WHERE p.userId = :userId")
    int incrementRunStats(@Param("userId") String userId, @Param("distance") long distanceMeters);

    // Admin kết luận buổi chạy gian lận (CONFIRMED_CHEAT): bỏ buổi đó khỏi tổng. Không xuống dưới 0
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE UserProfile p SET p.totalDistanceM = CASE WHEN p.totalDistanceM > :distance "
            + "THEN p.totalDistanceM - :distance ELSE 0 END, "
            + "p.totalRuns = CASE WHEN p.totalRuns > 0 THEN p.totalRuns - 1 ELSE 0 END WHERE p.userId = :userId")
    int decrementRunStats(@Param("userId") String userId, @Param("distance") long distanceMeters);

    // ---- Thống kê cho admin ----

    @Query("SELECT p.accountStatus AS status, COUNT(p) AS total FROM UserProfile p GROUP BY p.accountStatus")
    List<StatusCount> countByAccountStatus();

    long countByOnboardingCompletedAtIsNotNullAndAccountStatusNot(AccountStatus status);

    // Gom theo tháng theo giờ Việt Nam: người đăng ký lúc 23h ngày cuối tháng (giờ VN) tính vào tháng đó
    @Query(value = "SELECT to_char(created_at AT TIME ZONE 'Asia/Ho_Chi_Minh', 'YYYY-MM') AS month, COUNT(*) AS total "
            + "FROM user_profiles WHERE created_at >= :from AND account_status <> 'DELETED' "
            + "GROUP BY 1 ORDER BY 1", nativeQuery = true)
    List<MonthCount> countNewUsersByMonth(@Param("from") LocalDateTime from);

    @Query(value = "SELECT COALESCE(h.gender, 'UNKNOWN') AS label, COUNT(*) AS total "
            + "FROM user_profiles p LEFT JOIN health_profiles h ON h.user_id = p.user_id "
            + "WHERE p.account_status <> 'DELETED' GROUP BY 1", nativeQuery = true)
    List<LabelCount> countByGender();

    @Query(value = "SELECT CASE "
            + "  WHEN p.date_of_birth IS NULL THEN 'UNKNOWN' "
            + "  WHEN a.years < 18 THEN 'UNDER_18' "
            + "  WHEN a.years < 25 THEN '18_24' "
            + "  WHEN a.years < 35 THEN '25_34' "
            + "  WHEN a.years < 45 THEN '35_44' "
            + "  WHEN a.years < 55 THEN '45_54' "
            + "  ELSE '55_PLUS' END AS label, COUNT(*) AS total "
            + "FROM user_profiles p "
            + "LEFT JOIN LATERAL (SELECT date_part('year', age((now() AT TIME ZONE 'Asia/Ho_Chi_Minh')::date, p.date_of_birth)) AS years) a ON TRUE "
            + "WHERE p.account_status <> 'DELETED' GROUP BY 1", nativeQuery = true)
    List<LabelCount> countByAgeGroup();

    interface StatusCount {
        AccountStatus getStatus();

        long getTotal();
    }

    interface MonthCount {
        String getMonth();

        long getTotal();
    }

    interface LabelCount {
        String getLabel();

        long getTotal();
    }
}
