package DoAn2026.DeviceService.Repository;

import DoAn2026.DeviceService.Entity.DeviceHistory;
import DoAn2026.DeviceService.Enums.DeviceHistoryEventType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

// EntityGraph lấy kèm device để có deviceCode mà không N+1
public interface DeviceHistoryRepository extends JpaRepository<DeviceHistory, Long> {

    @EntityGraph(attributePaths = "device")
    Page<DeviceHistory> findByUserIdOrderByCreatedAtDesc(String userId, Pageable pageable);

    @EntityGraph(attributePaths = "device")
    Page<DeviceHistory> findByUserIdAndEventTypeOrderByCreatedAtDesc(String userId, DeviceHistoryEventType eventType,
                                                                     Pageable pageable);

    @EntityGraph(attributePaths = "device")
    Page<DeviceHistory> findByDeviceIdOrderByCreatedAtDesc(String deviceId, Pageable pageable);

    @EntityGraph(attributePaths = "device")
    Page<DeviceHistory> findByDeviceIdAndEventTypeOrderByCreatedAtDesc(String deviceId, DeviceHistoryEventType eventType,
                                                                       Pageable pageable);

    // Lịch sử một loại sự kiện của thiết bị trong khoảng thời gian (API nội bộ cho trang admin của Running)
    List<DeviceHistory> findByDeviceIdAndEventTypeAndCreatedAtBetweenOrderByCreatedAtAsc(
            String deviceId, DeviceHistoryEventType eventType, LocalDateTime from, LocalDateTime to);
}
