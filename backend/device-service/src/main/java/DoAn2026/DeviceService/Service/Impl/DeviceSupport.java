package DoAn2026.DeviceService.Service.Impl;

import DoAn2026.Common.Exception.AppException;
import DoAn2026.DeviceService.Entity.Device;
import DoAn2026.DeviceService.Entity.DeviceHistory;
import DoAn2026.DeviceService.Enums.DeviceHistoryEventType;
import DoAn2026.DeviceService.Enums.DeviceHistoryReason;
import DoAn2026.DeviceService.Exception.DeviceErrorCode;
import DoAn2026.DeviceService.Repository.DeviceHistoryRepository;
import DoAn2026.DeviceService.Repository.DeviceRepository;
import DoAn2026.DeviceService.Service.DeviceBindingCache;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;


/**
 * Bước dùng chung giữa luồng người dùng, admin và listener: tải thiết bị, ghi lịch sử, làm mới cache.
 */
@Component
@RequiredArgsConstructor
class DeviceSupport {

    private final DeviceRepository deviceRepository;
    private final DeviceHistoryRepository historyRepository;
    private final DeviceBindingCache bindingCache;

    Device load(String deviceId) {
        return deviceRepository.findById(deviceId)
                .orElseThrow(() -> new AppException(DeviceErrorCode.DEVICE_NOT_FOUND));
    }

    // Khóa dòng thiết bị (SELECT ... FOR UPDATE) trong transaction hiện tại
    Device lock(String deviceId) {
        return deviceRepository.findByIdForUpdate(deviceId)
                .orElseThrow(() -> new AppException(DeviceErrorCode.DEVICE_NOT_FOUND));
    }

    void record(Device device, String userId, DeviceHistoryEventType eventType, DeviceHistoryReason reason,
                String note, String performedBy) {
        historyRepository.save(DeviceHistory.of(device, userId, eventType, reason, note, performedBy));
    }

    // Lưu thay đổi và ghi đè cache sau commit, để luồng MQTT không phát dữ liệu cho chủ cũ
    Device saveAndRefreshCache(Device device) {
        Device saved = deviceRepository.saveAndFlush(device);
        bindingCache.refreshAfterCommit(saved);
        return saved;
    }

    static Pageable newestFirst(int page, int size) {
        return PageRequest.of(page, size);
    }
}
