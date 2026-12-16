package DoAn2026.DeviceService.Repository;

import DoAn2026.Common.Enums.DeviceConnectionStatus;
import DoAn2026.DeviceService.Entity.Device;
import DoAn2026.DeviceService.Enums.DeviceLifecycleStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface DeviceRepository extends JpaRepository<Device, String>, JpaSpecificationExecutor<Device> {

    Optional<Device> findByDeviceCode(String deviceCode);

    boolean existsByDeviceCode(String deviceCode);

    // Ghép nối: tra theo HMAC của mã người dùng nhập (chỉ mục ux_devices_code_hash)
    Optional<Device> findByDeviceCodeHash(String deviceCodeHash);

    /**
     * SELECT ... FOR UPDATE: mọi thao tác ghép, gỡ ghép, giữ/trả thiết bị khóa dòng thiết bị trước rồi mới đếm/đổi,
     * nên nhiều request ghép cùng lúc vẫn không vượt giới hạn số tài khoản.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Device d WHERE d.id = :id")
    Optional<Device> findByIdForUpdate(@Param("id") String id);

    // Phiên sử dụng bắt đầu trước mốc (ứng viên để tự trả khi không còn bản tin)
    @Query("SELECT d.id FROM Device d WHERE d.activeUserId IS NOT NULL AND d.sessionStartedAt < :before")
    List<String> findSessionDevicesStartedBefore(@Param("before") LocalDateTime before);

    // Đối soát lúc khởi động
    List<Device> findByConnectionStatus(DeviceConnectionStatus status);

    /**
     * Chỉ cập nhật khi trạng thái thật sự đổi. Hai luồng cùng chuyển một thiết bị thì chỉ một luồng
     * nhận được 1; luồng còn lại nhận 0 và không ghi lịch sử, không phát event.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Device d SET d.connectionStatus = :to, d.lastSeenAt = :lastSeen "
            + "WHERE d.id = :id AND d.connectionStatus <> :to")
    int updateConnectionStatus(@Param("id") String id,
                               @Param("to") DeviceConnectionStatus to,
                               @Param("lastSeen") LocalDateTime lastSeen);

    // Cập nhật riêng để bản tin "online" không đụng tới version của thao tác admin đang chạy.
    // Gọi từ luồng MQTT (không có transaction sẵn) nên tự mở transaction
    @Transactional
    @Modifying
    @Query("UPDATE Device d SET d.firmwareVersion = :firmware "
            + "WHERE d.id = :id AND (d.firmwareVersion IS NULL OR d.firmwareVersion <> :firmware)")
    int updateFirmwareVersion(@Param("id") String id, @Param("firmware") String firmware);

    // Vị trí hợp lệ gần nhất (luật IMPOSSIBLE_TRAVEL): chỉ đọc khi Redis không có. Cột không ánh xạ vào entity
    @Query(value = "SELECT last_fix_lat AS lat, last_fix_lng AS lng, last_fix_at AS at FROM devices "
            + "WHERE id = :id AND last_fix_at IS NOT NULL", nativeQuery = true)
    Optional<LastFix> findLastFix(@Param("id") String id);

    // Gọi từ luồng MQTT (không có transaction sẵn) nên tự mở transaction
    @Transactional
    @Modifying
    @Query(value = "UPDATE devices SET last_fix_lat = :lat, last_fix_lng = :lng, last_fix_at = :at WHERE id = :id",
            nativeQuery = true)
    int updateLastFix(@Param("id") String id, @Param("lat") double lat, @Param("lng") double lng, @Param("at") LocalDateTime at);

    @Query("SELECT d.lifecycleStatus AS status, COUNT(d) AS total FROM Device d GROUP BY d.lifecycleStatus")
    List<LifecycleCount> countByLifecycle();

    @Query("SELECT d.connectionStatus AS status, COUNT(d) AS total FROM Device d GROUP BY d.connectionStatus")
    List<ConnectionCount> countByConnection();

    long countByLifecycleStatusAndConnectionStatus(DeviceLifecycleStatus lifecycleStatus,
                                                   DeviceConnectionStatus connectionStatus);

    long countByLifecycleStatusNotAndConnectionStatus(DeviceLifecycleStatus lifecycleStatus,
                                                      DeviceConnectionStatus connectionStatus);

    interface LastFix {
        Double getLat();

        Double getLng();

        LocalDateTime getAt();
    }

    interface LifecycleCount {
        DeviceLifecycleStatus getStatus();

        long getTotal();
    }

    interface ConnectionCount {
        DeviceConnectionStatus getStatus();

        long getTotal();
    }
}
