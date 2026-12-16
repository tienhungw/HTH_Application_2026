package DoAn2026.DeviceService.Repository;

import DoAn2026.Common.Enums.DeviceConnectionStatus;
import DoAn2026.DeviceService.Entity.Device;
import DoAn2026.DeviceService.Entity.DevicePairing;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import DoAn2026.DeviceService.Enums.DeviceLifecycleStatus;
import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;

/**
 * Điều kiện lọc cho danh sách thiết bị của admin; điều kiện null thì bỏ qua.
 */
public final class DeviceSpecifications {
    private DeviceSpecifications() {}

    private static final char ESCAPE = '\\';

    // Escape % và _ để từ khóa "a_b" không khớp mọi chuỗi kiểu "aXb"
    public static Specification<Device> keyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String pattern = "%" + escapeLike(keyword.trim().toLowerCase(Locale.ROOT)) + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("deviceCode")), pattern, ESCAPE),
                cb.like(cb.lower(root.get("name")), pattern, ESCAPE));
    }

    public static Specification<Device> lifecycleStatus(DeviceLifecycleStatus status) {
        return status == null ? null : (root, query, cb) -> cb.equal(root.get("lifecycleStatus"), status);
    }

    public static Specification<Device> connectionStatus(DeviceConnectionStatus status) {
        return status == null ? null : (root, query, cb) -> cb.equal(root.get("connectionStatus"), status);
    }

    // Thiết bị mà userId đang ghép (một trong các tài khoản ghép)
    public static Specification<Device> owner(String ownerUserId) {
        if (ownerUserId == null) {
            return null;
        }
        return (root, query, cb) -> {
            Subquery<Long> pairing = query.subquery(Long.class);
            Root<DevicePairing> p = pairing.from(DevicePairing.class);
            pairing.select(p.get("id")).where(
                    cb.equal(p.get("deviceId"), root.get("id")),
                    cb.equal(p.get("userId"), ownerUserId),
                    cb.isNull(p.get("unpairedAt")));
            return cb.exists(pairing);
        };
    }

    static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
