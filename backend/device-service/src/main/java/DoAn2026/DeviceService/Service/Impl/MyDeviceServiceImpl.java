package DoAn2026.DeviceService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.DeviceProperties;
import DoAn2026.DeviceService.Dto.Request.PairDeviceRequest;
import DoAn2026.DeviceService.Dto.Response.DeviceHistoryResponse;
import DoAn2026.DeviceService.Dto.Response.LatestTelemetryResponse;
import DoAn2026.DeviceService.Dto.Response.MyDeviceResponse;
import DoAn2026.DeviceService.Entity.Device;
import DoAn2026.DeviceService.Entity.DevicePairing;
import DoAn2026.DeviceService.Enums.DeviceHistoryEventType;
import DoAn2026.DeviceService.Enums.DeviceHistoryReason;
import DoAn2026.DeviceService.Enums.PairingEndReason;
import DoAn2026.DeviceService.Exception.DeviceErrorCode;
import DoAn2026.DeviceService.Exception.PairingLimitReachedException;
import DoAn2026.DeviceService.Mapper.DeviceMapper;
import DoAn2026.DeviceService.Repository.DeviceHistoryRepository;
import DoAn2026.DeviceService.Repository.DevicePairingRepository;
import DoAn2026.DeviceService.Repository.DeviceRepository;
import DoAn2026.DeviceService.Service.ConnectionStateService;
import DoAn2026.DeviceService.Service.DeviceCodeHasher;
import DoAn2026.DeviceService.Service.MyDeviceService;
import DoAn2026.DeviceService.Service.TelemetryIngestService;
import DoAn2026.DeviceService.Utils.DeviceCodeUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class MyDeviceServiceImpl implements MyDeviceService {

    private final DeviceRepository deviceRepository;
    private final DeviceHistoryRepository historyRepository;
    private final DevicePairingRepository pairingRepository;
    private final DevicePairingManager pairingManager;
    private final ConnectionStateService connectionState;
    private final TelemetryIngestService telemetryService;
    private final StringRedisTemplate redis;
    private final DeviceCodeHasher codeHasher;
    private final DeviceProperties properties;
    private final Clock clock;

    /**
     * Người dùng chỉ nhập mã thiết bị hth-&lt;MAC&gt;. Mã này là địa chỉ MAC, không bí mật như mã ghép nối cũ:
     * giới hạn số lần sai vẫn giữ để chặn dò hàng loạt, nhận nhầm/nhận trộm do admin gỡ ghép nối xử lý.
     * Một thiết bị ghép tối đa app.device.max-pairings-per-device tài khoản: người vượt giới hạn nhận
     * DEVICE_PAIRING_LIMIT_REACHED (mã đúng nên không tính vào bộ đếm nhập sai), lịch sử thiết bị ghi lại.
     * noRollbackFor: dòng lịch sử PAIRING_REJECTED_LIMIT phải được lưu dù trả lỗi.
     */
    @Override
    @Transactional(noRollbackFor = PairingLimitReachedException.class)
    public MyDeviceResponse pairDevice(PairDeviceRequest request) {
        String userId = SecurityUtils.getCurrentUserId();
        String failKey = RedisKeys.devicePairFailures(userId);
        int maxAttempts = properties.getPairing().getMaxFailedAttempts();
        ensureNotLocked(failKey, maxAttempts);

        String deviceCode = DeviceCodeUtils.normalize(request.getDeviceCode());
        if (!DeviceCodeUtils.isValid(deviceCode)) {
            throw registerFailure(failKey, maxAttempts);
        }
        // Tra theo HMAC (chỉ mục unique) thay vì theo mã gốc: xác nhận đúng thiết bị admin đã đăng ký với khóa hiện tại
        Optional<Device> found = deviceRepository.findByDeviceCodeHash(codeHasher.hash(deviceCode));
        // Chưa đăng ký và sai mã trả cùng một lỗi để không dò được thiết bị nào đã đăng ký
        if (found.isEmpty() || !codeHasher.matches(deviceCode, found.get().getDeviceCodeHash())) {
            throw registerFailure(failKey, maxAttempts);
        }
        redis.delete(failKey);

        // Khóa dòng thiết bị rồi mới đếm: nhiều request ghép cùng lúc vẫn không vượt giới hạn.
        // App gửi lại request (mạng chập chờn) thì trả kết quả như lần trước, không báo lỗi
        Device device = pairingManager.pair(found.get().getId(), userId);
        return toMyDevice(device, userId);
    }

    @Override
    @Transactional(readOnly = true)
    public MyDeviceResponse getMyDevice() {
        String userId = SecurityUtils.getCurrentUserId();
        return pairingRepository.findByUserIdAndUnpairedAtIsNull(userId)
                .flatMap(pairing -> deviceRepository.findById(pairing.getDeviceId()))
                .map(device -> toMyDevice(device, userId))
                .orElse(null);
    }

    // Chỉ gỡ ghép của chính tài khoản này (giải phóng một chỗ); dữ liệu thiết bị không còn phát cho người này
    @Override
    @Transactional
    public void unpairMyDevice() {
        String userId = SecurityUtils.getCurrentUserId();
        DevicePairing pairing = pairingRepository.findByUserIdAndUnpairedAtIsNull(userId)
                .orElseThrow(() -> new AppException(DeviceErrorCode.NO_DEVICE_PAIRED));
        pairingManager.unpair(pairing.getDeviceId(), userId, PairingEndReason.USER_REQUEST,
                DeviceHistoryReason.USER_REQUEST, null, userId, DeviceErrorCode.NO_DEVICE_PAIRED);
    }

    // Lọc theo user_id: gồm cả thiết bị cũ người này từng dùng, không thấy lịch sử của người khác
    @Override
    @Transactional(readOnly = true)
    public PageResponse<DeviceHistoryResponse> getMyHistory(DeviceHistoryEventType eventType, int page, int size) {
        String userId = SecurityUtils.getCurrentUserId();
        Page<DeviceHistoryResponse> result = (eventType == null
                ? historyRepository.findByUserIdOrderByCreatedAtDesc(userId, DeviceSupport.newestFirst(page, size))
                : historyRepository.findByUserIdAndEventTypeOrderByCreatedAtDesc(userId, eventType,
                        DeviceSupport.newestFirst(page, size)))
                .map(DeviceMapper::toHistory);
        return PageResponse.from(result);
    }

    /**
     * Riêng tư khi dùng chung thiết bị: chỉ người đang dùng (hoặc người vừa kết thúc phiên trong
     * app.device.latest-grace) thấy tọa độ và nhịp tim. Người ghép khác chỉ thấy online/offline, gpsReady,
     * heartRateReady và inUseByAnotherAccount, để không theo dõi được vị trí của nhau.
     */
    @Override
    @Transactional(readOnly = true)
    public LatestTelemetryResponse getMyLatestTelemetry() {
        String userId = SecurityUtils.getCurrentUserId();
        Device device = pairingRepository.findByUserIdAndUnpairedAtIsNull(userId)
                .flatMap(pairing -> deviceRepository.findById(pairing.getDeviceId()))
                .orElseThrow(() -> new AppException(DeviceErrorCode.NO_DEVICE_PAIRED));
        LatestTelemetryResponse latest = telemetryService.findLatest(device.getId());
        if (latest == null) {
            throw new AppException(DeviceErrorCode.NO_RECENT_TELEMETRY);
        }
        latest.setConnectionStatus(device.getConnectionStatus());
        latest.setGpsReady(latest.getLatitude() != null && latest.getLongitude() != null);
        latest.setHeartRateReady(latest.getHeartRate() != null);
        latest.setInUseByAnotherAccount(device.isInUseByAnotherAccount(userId));
        if (!canSeeMeasurements(device, userId, TimeUtils.now(clock))) {
            latest.setHeartRate(null);
            latest.setLatitude(null);
            latest.setLongitude(null);
        }
        return latest;
    }

    boolean canSeeMeasurements(Device device, String userId, LocalDateTime now) {
        if (device.isInUseBy(userId)) {
            return true;
        }
        return userId.equals(device.getLastSessionUserId()) && device.getLastSessionEndedAt() != null
                && device.getLastSessionEndedAt().isAfter(now.minus(properties.getLatestGrace()));
    }

    private MyDeviceResponse toMyDevice(Device device, String userId) {
        DevicePairing mine = pairingRepository.findByUserIdAndUnpairedAtIsNull(userId)
                .filter(p -> p.getDeviceId().equals(device.getId()))
                .orElse(null);
        return DeviceMapper.toMyDevice(device, connectionState.lastSeenOf(device), mine,
                pairingManager.activePairingCount(device.getId()), properties.getMaxPairingsPerDevice());
    }

    private void ensureNotLocked(String failKey, int maxAttempts) {
        String raw = redis.opsForValue().get(failKey);
        long failures = raw == null ? 0 : Long.parseLong(raw);
        if (failures >= maxAttempts) {
            throw tooManyAttempts(failKey);
        }
    }

    // INCR nguyên tử: nhiều request đoán song song vẫn bị đếm đúng; lần đầu đặt TTL để tự mở khóa
    private AppException registerFailure(String failKey, int maxAttempts) {
        Long failures = redis.opsForValue().increment(failKey);
        long count = failures == null ? 1 : failures;
        if (count == 1) {
            redis.expire(failKey, properties.getPairing().getLockDuration());
        }
        long remaining = maxAttempts - count;
        if (remaining <= 0) {
            return tooManyAttempts(failKey);
        }
        return new AppException(DeviceErrorCode.DEVICE_PAIRING_FAILED, new Object[]{remaining},
                Map.of("remainingAttempts", remaining));
    }

    private AppException tooManyAttempts(String failKey) {
        Long ttl = redis.getExpire(failKey, TimeUnit.SECONDS);
        long seconds = (ttl == null || ttl < 1) ? properties.getPairing().getLockDuration().toSeconds() : ttl;
        long minutes = Math.max(1, (seconds + 59) / 60);
        return new AppException(DeviceErrorCode.PAIRING_TOO_MANY_ATTEMPTS, new Object[]{minutes},
                Map.of("retryAfterMinutes", minutes));
    }
}
