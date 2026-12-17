package DoAn2026.SocialService.Repository;

import DoAn2026.SocialService.Entity.Report;
import DoAn2026.SocialService.Enums.ReportStatus;
import DoAn2026.SocialService.Enums.ReportType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ReportRepository extends JpaRepository<Report, Long>, JpaSpecificationExecutor<Report> {

    Page<Report> findByReporterIdOrderByCreatedAtDesc(String reporterId, Pageable pageable);

    Page<Report> findByReporterIdAndStatusOrderByCreatedAtDesc(String reporterId, ReportStatus status, Pageable pageable);

    @Query("SELECT r.status AS status, r.type AS type, COUNT(r) AS total FROM Report r GROUP BY r.status, r.type")
    List<StatusTypeCount> countByStatusAndType();

    // Gom theo tháng giờ Việt Nam (server và database chạy UTC); tháng không có báo cáo không có dòng
    @Query(value = "SELECT to_char(date_trunc('month', created_at AT TIME ZONE 'Asia/Ho_Chi_Minh'), 'YYYY-MM') AS month, "
            + "COUNT(*) AS total FROM reports WHERE created_at >= :since GROUP BY 1", nativeQuery = true)
    List<MonthCount> countByMonthSince(@Param("since") LocalDateTime since);

    interface StatusTypeCount {
        ReportStatus getStatus();

        ReportType getType();

        long getTotal();
    }

    interface MonthCount {
        String getMonth();

        long getTotal();
    }
}
