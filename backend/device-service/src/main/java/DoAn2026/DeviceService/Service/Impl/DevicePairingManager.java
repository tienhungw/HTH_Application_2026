package DoAn2026.DeviceService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Exception.AppException;
import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.DeviceProperties;
import DoAn2026.DeviceService.Entity.Device;
import DoAn2026.DeviceService.Entity.DevicePairing;
import DoAn2026.DeviceService.Enums.DeviceHistoryEventType;
import DoAn2026.DeviceService.Enums.DeviceHistoryReason;
import DoAn2026.DeviceService.Enums.DeviceLifecycleStatus;
import DoAn2026.DeviceService.Enums.PairingEndReason;
import DoAn2026.DeviceService.Exception.DeviceErrorCode;
import DoAn2026.DeviceService.Exception.PairingLimitReachedException;
import DoAn2026.DeviceService.Repository.DevicePairingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Quy tắc ghép thiết bị và phiên sử dụng. Mọi method phải chạy trong transaction của nơi gọi và luôn khóa dòng
 * thiết bị trước (SELECT ... FOR UPDATE) rồi mới đếm/đổi:
 * - Một thiết bị tối đa app.device.max-pairings-per-device tài khoản; mỗi tài khoản một thiết bị.
 * - Phiên sử dụng: tối đa một người đang dùng thiết bị (giữ cho một buổi chạy); bản tin cảm biến thuộc về người này.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DevicePairingManager {

    private final DevicePairingRepository pairingRepository;
    private final DeviceSupport support;
    private final DeviceProperties properties;
    private final Clock clock;

    /**
     * Ghép userId với thiết bị. Thứ tự: đã ghép thiết bị này (trả lại, không lỗi) -> vô hiệu hóa -> đủ tài khoản ->
     * người dùng đã có thiết bị khác. Đủ tài khoản thì ghi lịch sử PAIRING_REJECTED_LIMIT rồi ném
     * PairingLimitReachedException (nơi gọi không rollback lỗi này để lịch sử được lưu); các tài khoản đang ghép
     * không nhận thông báo gì.
     */
    public Device pair(String deviceId, String userId) {
        Device device = support.lock(deviceId);
        Optional<DevicePairing> mine = pairingRepository.findByUserIdAndUnpairedAtIsNull(userId);
        if (mine.isPresent() && mine.get().getDeviceId().equals(deviceId)) {
            return device;
        }
        if (device.getLifecycleStatus() == DeviceLifecycleStatus.DISABLED) {
            throw new AppException(DeviceErrorCode.DEVICE_DISABLED);
        }
        int max = properties.getMaxPairingsPerDevice();
        if (pairingRepository.countByDeviceIdAndUnpairedAtIsNull(deviceId) >= max) {
            support.record(device, userId, DeviceHistoryEventType.PAIRING_REJECTED_LIMIT,
                    DeviceHistoryReason.PAIRING_LIMIT, null, userId);
            log.info("Pairing of user {} to device {} rejected: already {} accounts", userId, device.getDeviceCode(), max);
            throw new PairingLimitReachedException(max);
        }
        if (mine.isPresent()) {
            throw new AppException(DeviceErrorCode.USER_ALREADY_HAS_DEVICE);
        }
        try {
            pairingRepository.saveAndFlush(DevicePairing.builder()
                    .deviceId(deviceId)
                    .userId(userId)
                    .pairedAt(TimeUtils.now(clock))
                    .build());
        } catch (DataIntegrityViolationException e) {
            // Người này ghép thiết bị khác cùng lúc: ux_pairings_active_user chặn lại
            throw new AppException(DeviceErrorCode.USER_ALREADY_HAS_DEVICE);
        }
        device.markPaired();
        device = support.saveAndRefreshCache(device);
        support.record(device, userId, DeviceHistoryEventType.PAIRED, DeviceHistoryReason.USER_REQUEST, null, userId);
        log.info("Device {} paired to user {}", device.getDeviceCode(), userId);
        return device;
    }

    /**
     * Gỡ ghép của một tài khoản, giải phóng một chỗ. Người đó đang dùng thiết bị thì phiên sử dụng cũng kết thúc.
     *
     * @throws AppException notPaired nếu tài khoản không ghép thiết bị này
     */
    public Device unpair(String deviceId, String userId, PairingEndReason reason, DeviceHistoryReason historyReason,
                         String note, String performedBy, DeviceErrorCode notPaired) {
        Device device = support.lock(deviceId);
        DevicePairing pairing = pairingRepository.findByUserIdAndUnpairedAtIsNull(userId)
                .filter(p -> p.getDeviceId().equals(deviceId))
                .orElseThrow(() -> new AppException(notPaired));
        LocalDateTime now = TimeUtils.now(clock);
        pairing.end(reason, now);
        pairingRepository.save(pairing);
        if (device.isInUseBy(userId)) {
            endSession(device, historyReason, now);
        }
        device.markUnpaired(pairingRepository.countByDeviceIdAndUnpairedAtIsNull(deviceId));
        device = support.saveAndRefreshCache(device);
        support.record(device, userId, DeviceHistoryEventType.UNPAIRED, historyReason, note, performedBy);
        return device;
    }

    /**
     * Gỡ mọi ghép (admin gỡ ghép thiết bị, vô hiệu hóa thiết bị) và kết thúc phiên sử dụng.
     *
     * @return số ghép đã gỡ
     */
    public int unpairAll(Device lockedDevice, PairingEndReason reason, DeviceHistoryReason historyReason,
                         String note, String performedBy) {
        LocalDateTime now = TimeUtils.now(clock);
        List<DevicePairing> pairings =
                pairingRepository.findByDeviceIdAndUnpairedAtIsNullOrderByPairedAtAsc(lockedDevice.getId());
        if (lockedDevice.hasActiveSession()) {
            endSession(lockedDevice, historyReason, now);
        }
        for (DevicePairing pairing : pairings) {
            pairing.end(reason, now);
            pairingRepository.save(pairing);
            support.record(lockedDevice, pairing.getUserId(), DeviceHistoryEventType.UNPAIRED, historyReason, note,
                    performedBy);
        }
        lockedDevice.markUnpaired(0);
        return pairings.size();
    }

    /**
     * Giữ thiết bị cho buổi chạy runId của userId (Running Service gọi khi bắt đầu chạy).
     * Gọi lại với cùng runId thì không đổi gì. Người này còn giữ cho buổi chạy cũ (mất lệnh trả) thì thay bằng buổi mới.
     */
    public Device acquireSession(String deviceId, String userId, String runId) {
        Device device = support.lock(deviceId);
        boolean paired = pairingRepository.findByUserIdAndUnpairedAtIsNull(userId)
                .map(p -> p.getDeviceId().equals(deviceId))
                .orElse(false);
        if (!paired) {
            throw new AppException(DeviceErrorCode.DEVICE_NOT_PAIRED);
        }
        if (device.getLifecycleStatus() == DeviceLifecycleStatus.DISABLED) {
            throw new AppException(DeviceErrorCode.DEVICE_DISABLED);
        }
        if (device.isInUseByAnotherAccount(userId)) {
            throw new AppException(DeviceErrorCode.DEVICE_IN_USE);
        }
        if (device.isInUseBy(userId) && runId.equals(device.getActiveRunId())) {
            return device;
        }
        device.startSession(userId, runId, TimeUtils.now(clock));
        device = support.saveAndRefreshCache(device);
        support.record(device, userId, DeviceHistoryEventType.SESSION_STARTED, DeviceHistoryReason.RUN_STARTED,
                "run " + runId, userId);
        log.info("Device {} reserved by user {} for run {}", device.getDeviceCode(), userId, runId);
        return device;
    }

    /**
     * Trả thiết bị khi buổi chạy runId kết thúc. Thiết bị không còn giữ cho buổi chạy này (đã trả, đã tự trả, đã giữ
     * cho buổi khác) thì không làm gì: Running Service thử lại nhiều lần không gây tác dụng phụ.
     *
     * @return true nếu vừa trả
     */
    public boolean releaseSession(String deviceId, String runId, DeviceHistoryReason reason) {
        Device device = support.lock(deviceId);
        if (!device.hasActiveSession() || !runId.equals(device.getActiveRunId())) {
            return false;
        }
        endSession(device, reason, TimeUtils.now(clock));
        support.saveAndRefreshCache(device);
        return true;
    }

    /**
     * Tự trả phiên giữ quá lâu mà không có bản tin nào (mất lệnh trả từ Running Service).
     *
     * @param lastActivity lần cuối nhận bản tin từ thiết bị (null nếu không biết)
     */
    public boolean releaseIfIdle(String deviceId, LocalDateTime lastActivity, LocalDateTime cutoff) {
        Device device = support.lock(deviceId);
        if (!device.hasActiveSession()) {
            return false;
        }
        LocalDateTime latest = device.getSessionStartedAt();
        if (lastActivity != null && lastActivity.isAfter(latest)) {
            latest = lastActivity;
        }
        if (!latest.isBefore(cutoff)) {
            return false;
        }
        endSession(device, DeviceHistoryReason.SESSION_IDLE_TIMEOUT, TimeUtils.now(clock));
        support.saveAndRefreshCache(device);
        return true;
    }

    public long activePairingCount(String deviceId) {
        return pairingRepository.countByDeviceIdAndUnpairedAtIsNull(deviceId);
    }

    private void endSession(Device device, DeviceHistoryReason reason, LocalDateTime now) {
        String runId = device.getActiveRunId();
        String user = device.endSession(now);
        support.record(device, user, DeviceHistoryEventType.SESSION_ENDED, reason, runId == null ? null : "run " + runId,
                null);
        log.info("Device {} released by user {} ({})", device.getDeviceCode(), user, reason);
    }
}
