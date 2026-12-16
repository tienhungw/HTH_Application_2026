package DoAn2026.DeviceService.Repository;

import DoAn2026.DeviceService.Entity.DevicePairing;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DevicePairingRepository extends JpaRepository<DevicePairing, Long> {

    // Ghép đang hoạt động của một người (mỗi người tối đa một: ux_pairings_active_user)
    Optional<DevicePairing> findByUserIdAndUnpairedAtIsNull(String userId);

    // Ghép đang hoạt động của thiết bị, ghép sớm nhất trước
    List<DevicePairing> findByDeviceIdAndUnpairedAtIsNullOrderByPairedAtAsc(String deviceId);

    long countByDeviceIdAndUnpairedAtIsNull(String deviceId);

    // Số ghép đang hoạt động của nhiều thiết bị (một truy vấn cho cả trang admin)
    @Query("SELECT p.deviceId AS deviceId, COUNT(p) AS total FROM DevicePairing p "
            + "WHERE p.unpairedAt IS NULL AND p.deviceId IN :deviceIds GROUP BY p.deviceId")
    List<DeviceCount> countActiveByDeviceIds(@Param("deviceIds") Collection<String> deviceIds);

    // Ghép đang hoạt động của nhiều thiết bị, sớm nhất trước (người ghép đầu tiên hiển thị là "chủ")
    @Query("SELECT p FROM DevicePairing p WHERE p.unpairedAt IS NULL AND p.deviceId IN :deviceIds "
            + "ORDER BY p.pairedAt ASC")
    List<DevicePairing> findActiveByDeviceIds(@Param("deviceIds") Collection<String> deviceIds);

    // Thống kê: số thiết bị có từ minPairings ghép đang hoạt động trở lên
    @Query(value = "SELECT COUNT(*) FROM (SELECT device_id FROM device_pairings WHERE unpaired_at IS NULL "
            + "GROUP BY device_id HAVING COUNT(*) >= :minPairings) t", nativeQuery = true)
    long countDevicesWithAtLeast(@Param("minPairings") int minPairings);

    interface DeviceCount {
        String getDeviceId();

        long getTotal();
    }
}
