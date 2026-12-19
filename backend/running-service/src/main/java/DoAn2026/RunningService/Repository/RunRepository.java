package DoAn2026.RunningService.Repository;

import DoAn2026.Common.Enums.RunIntegrityStatus;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Enums.RunStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RunRepository extends JpaRepository<Run, String>, JpaSpecificationExecutor<Run> {

    List<RunStatus> ACTIVE = List.of(RunStatus.RUNNING, RunStatus.PAUSED);

    Optional<Run> findFirstByUserIdAndStatusIn(String userId, Collection<RunStatus> statuses);

    default Optional<Run> findActive(String userId) {
        return findFirstByUserIdAndStatusIn(userId, ACTIVE);
    }

    // Thống kê admin: số buổi từng bị gắn cờ (mọi trạng thái khác CLEAN) bắt đầu từ mốc
    long countByIntegrityStatusNotAndStartedAtGreaterThanEqual(RunIntegrityStatus status, LocalDateTime since);

    boolean existsByUserIdAndStatusIn(String userId, Collection<RunStatus> statuses);

    /**
     * Khóa dòng buổi chạy đang diễn ra: luồng dữ liệu cảm biến, các API tạm dừng/tiếp tục/kết thúc và job
     * cùng khóa một dòng nên không bao giờ chạy chồng lên nhau.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Run r where r.userId = :userId and r.status in :statuses")
    Optional<Run> lockByUserIdAndStatusIn(@Param("userId") String userId, @Param("statuses") Collection<RunStatus> statuses);

    default Optional<Run> lockActive(String userId) {
        return lockByUserIdAndStatusIn(userId, ACTIVE);
    }

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Run r where r.id = :id")
    Optional<Run> lockById(@Param("id") String id);

    Optional<Run> findByIdAndUserIdAndStatus(String id, String userId, RunStatus status);

    // Lần chạy gần nhất tính thành tích (trang chủ)
    Optional<Run> findFirstByUserIdAndStatusAndCountedTrueOrderByStartedAtDesc(String userId, RunStatus status);

    // Đường đã chạy dựng lúc kết thúc (TrackGeometry, từ bộ đệm đủ điểm hoặc điểm mốc); wkt null thì NULL (ít hơn 2 điểm)
    @Modifying(flushAutomatically = true)
    @Query(value = """
            UPDATE runs SET track_geom = CASE WHEN CAST(:wkt AS text) IS NULL THEN NULL
                                              ELSE ST_GeomFromText(CAST(:wkt AS text), 4326) END
            WHERE id = :runId""", nativeQuery = true)
    int writeTrackGeometry(@Param("runId") String runId, @Param("wkt") String wkt);

    // Tạm dừng lâu hơn ngưỡng: tính từ lần chuyển trạng thái cuối (lúc bấm tạm dừng)
    @Query(value = """
            SELECT r.id FROM runs r
            WHERE r.status = 'PAUSED'
              AND (SELECT max(l.created_at) FROM run_status_logs l WHERE l.run_id = r.id) < :cutoff""",
            nativeQuery = true)
    List<String> findPausedSince(@Param("cutoff") LocalDateTime cutoff);

    @Query(value = """
            SELECT r.id FROM runs r
            WHERE r.status = 'RUNNING' AND coalesce(r.last_point_at, r.started_at) < :cutoff""",
            nativeQuery = true)
    List<String> findRunningWithoutDataSince(@Param("cutoff") LocalDateTime cutoff);

    @Query(value = """
            SELECT r.distance_m AS distanceM, r.active_duration_ms AS activeDurationMs FROM runs r
            WHERE r.user_id = :userId AND r.status = 'FINISHED' AND r.counted
              AND r.integrity_status <> 'CONFIRMED_CHEAT' AND r.distance_m >= :minDistance
            ORDER BY r.finished_at DESC
            LIMIT :limit""", nativeQuery = true)
    List<PaceSample> findPaceSamples(@Param("userId") String userId, @Param("minDistance") double minDistance,
                                     @Param("limit") int limit);

    // Dữ liệu vị trí là dữ liệu cá nhân: xóa hết khi người dùng xóa tài khoản (điểm GPS xóa theo ON DELETE CASCADE)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "DELETE FROM runs WHERE user_id = :userId", nativeQuery = true)
    int deleteAllByUserId(@Param("userId") String userId);

    interface PaceSample {
        double getDistanceM();

        long getActiveDurationMs();
    }
}
