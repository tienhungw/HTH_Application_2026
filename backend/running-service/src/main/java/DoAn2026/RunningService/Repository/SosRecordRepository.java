package DoAn2026.RunningService.Repository;

import DoAn2026.RunningService.Entity.SosRecord;
import DoAn2026.RunningService.Enums.SosSource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;


public interface SosRecordRepository extends JpaRepository<SosRecord, String> {

    // Dựng lại trạng thái cảnh báo: buổi chạy đã gửi SOS tự động thì không cảnh báo nữa
    boolean existsByRunIdAndSource(String runId, SosSource source);

    @Modifying(flushAutomatically = true)
    @Query(value = "DELETE FROM sos_requests WHERE user_id = :userId", nativeQuery = true)
    int deleteAllByUserId(@Param("userId") String userId);
}
