package DoAn2026.DeviceService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Enums.DeviceConnectionStatus;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.DeviceProperties;
import DoAn2026.DeviceService.Dto.Request.PairDeviceRequest;
import DoAn2026.DeviceService.Dto.Response.LatestTelemetryResponse;
import DoAn2026.DeviceService.Dto.Response.MyDeviceResponse;
import DoAn2026.DeviceService.Entity.Device;
import DoAn2026.DeviceService.Entity.DevicePairing;
import DoAn2026.DeviceService.Enums.DeviceHistoryEventType;
import DoAn2026.DeviceService.Enums.DeviceHistoryReason;
import DoAn2026.DeviceService.Enums.DeviceLifecycleStatus;
import DoAn2026.DeviceService.Enums.PairingEndReason;
import DoAn2026.DeviceService.Exception.DeviceErrorCode;
import DoAn2026.DeviceService.Exception.PairingLimitReachedException;
import DoAn2026.DeviceService.Repository.DeviceHistoryRepository;
import DoAn2026.DeviceService.Repository.DevicePairingRepository;
import DoAn2026.DeviceService.Repository.DeviceRepository;
import DoAn2026.DeviceService.Service.ConnectionStateService;
import DoAn2026.DeviceService.Service.DeviceCodeHasher;
import DoAn2026.DeviceService.Service.TelemetryIngestService;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MyDeviceServiceImplTest {

    private static final String USER_ID = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee";
    private static final String CODE = "hth-246f28abcdef";
    private static final String UNREGISTERED_CODE = "hth-000000000000";
    private static final String FAIL_KEY = RedisKeys.devicePairFailures(USER_ID);
    // Dùng hasher thật với khóa test: kiểm tra đúng luồng băm rồi tra cứu, không mock
    private static final DeviceCodeHasher HASHER = new DeviceCodeHasher(properties());
    private static final String CODE_HASH = HASHER.hash(CODE);

    @Mock
    private DeviceRepository deviceRepository;
    @Mock
    private DeviceHistoryRepository historyRepository;
    @Mock
    private DeviceSupport support;
    @Mock
    private ConnectionStateService connectionState;
    @Mock
    private TelemetryIngestService telemetryService;
    @Mock
    private DevicePairingRepository pairingRepository;
    @Mock
    private DevicePairingManager pairingManager;
    @Mock
    private StringRedisTemplate redis;
    @Mock
    private ValueOperations<String, String> valueOps;

    private static final LocalDateTime NOW = TimeUtils.parse("2026-10-30T04:00:00Z");

    private MyDeviceServiceImpl service;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(USER_ID, null, List.of()));
        when(redis.opsForValue()).thenReturn(valueOps);
        service = new MyDeviceServiceImpl(deviceRepository, historyRepository, pairingRepository, pairingManager,
                connectionState, telemetryService, redis, HASHER, properties(), Clock.fixed(TimeUtils.toInstant(NOW), ZoneOffset.UTC));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void pair_registeredCode_delegatesToManagerAndClearsFailures() {
        Device device = device(DeviceLifecycleStatus.AVAILABLE);
        when(deviceRepository.findByDeviceCodeHash(CODE_HASH)).thenReturn(Optional.of(device));
        when(pairingManager.pair(device.getId(), USER_ID)).thenReturn(device);
        when(pairingRepository.findByUserIdAndUnpairedAtIsNull(USER_ID)).thenReturn(Optional.of(pairing(device, USER_ID)));
        when(pairingManager.activePairingCount(device.getId())).thenReturn(2L);

        // Người dùng chép MAC từ nhãn: chữ hoa, có dấu hai chấm, có khoảng trắng hai đầu → vẫn khớp
        MyDeviceResponse response = service.pairDevice(request(" HTH-24:6F:28:AB:CD:EF "));

        assertThat(response.getDeviceCode()).isEqualTo(CODE);
        assertThat(response.getPairedAccountCount()).isEqualTo(2);
        assertThat(response.getMaxPairings()).isEqualTo(3);
        assertThat(response.isInUseByAnotherAccount()).isFalse();
        verify(redis).delete(FAIL_KEY);
    }

    @Test
    void pair_limitReached_isNotCountedAsWrongCode() {
        Device device = device(DeviceLifecycleStatus.PAIRED);
        when(deviceRepository.findByDeviceCodeHash(CODE_HASH)).thenReturn(Optional.of(device));
        when(pairingManager.pair(device.getId(), USER_ID)).thenThrow(new PairingLimitReachedException(3));

        assertThatThrownBy(() -> service.pairDevice(request(CODE)))
                .isInstanceOfSatisfying(AppException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(DeviceErrorCode.DEVICE_PAIRING_LIMIT_REACHED);
                    assertThat(ex.getArgs()).containsExactly(3);
                });
        // Mã đúng: bộ đếm sai được xóa, không tăng
        verify(valueOps, never()).increment(FAIL_KEY);
        verify(redis).delete(FAIL_KEY);
    }

    @Test
    void pairDevice_doesNotRollbackLimitError() throws Exception {
        // Lịch sử PAIRING_REJECTED_LIMIT ghi trong cùng transaction phải được commit dù trả lỗi
        org.springframework.transaction.annotation.Transactional tx = MyDeviceServiceImpl.class
                .getMethod("pairDevice", PairDeviceRequest.class)
                .getAnnotation(org.springframework.transaction.annotation.Transactional.class);
        assertThat(tx.noRollbackFor()).containsExactly(PairingLimitReachedException.class);
    }

    @Test
    void latest_activeUser_seesMeasurements() {
        Device device = device(DeviceLifecycleStatus.PAIRED);
        device.startSession(USER_ID, UUID.randomUUID().toString(), NOW.minusSeconds(60));
        mockLatest(device);

        LatestTelemetryResponse latest = service.getMyLatestTelemetry();

        assertThat(latest.getLatitude()).isEqualTo(21.0285);
        assertThat(latest.getHeartRate()).isEqualTo(140.0);
        assertThat(latest.getInUseByAnotherAccount()).isFalse();
    }

    @Test
    void latest_otherPairedAccount_seesOnlyReadiness() {
        Device device = device(DeviceLifecycleStatus.PAIRED);
        device.startSession(UUID.randomUUID().toString(), UUID.randomUUID().toString(), NOW.minusSeconds(60));
        mockLatest(device);

        LatestTelemetryResponse latest = service.getMyLatestTelemetry();

        // Không thấy vị trí, nhịp tim của người đang dùng; chỉ biết thiết bị đã sẵn sàng
        assertThat(latest.getLatitude()).isNull();
        assertThat(latest.getLongitude()).isNull();
        assertThat(latest.getHeartRate()).isNull();
        assertThat(latest.getGpsReady()).isTrue();
        assertThat(latest.getHeartRateReady()).isTrue();
        assertThat(latest.getInUseByAnotherAccount()).isTrue();
        assertThat(latest.getConnectionStatus()).isEqualTo(DeviceConnectionStatus.ONLINE);
    }

    @Test
    void latest_justFinishedUser_seesMeasurementsWithinGrace() {
        Device device = device(DeviceLifecycleStatus.PAIRED);
        device.startSession(USER_ID, UUID.randomUUID().toString(), NOW.minusSeconds(3600));
        device.endSession(NOW.minusSeconds(240));
        mockLatest(device);
        assertThat(service.getMyLatestTelemetry().getLatitude()).isEqualTo(21.0285);

        Device later = device(DeviceLifecycleStatus.PAIRED);
        later.startSession(USER_ID, UUID.randomUUID().toString(), NOW.minusSeconds(3600));
        later.endSession(NOW.minusSeconds(301));
        mockLatest(later);
        assertThat(service.getMyLatestTelemetry().getLatitude()).isNull();
    }

    @Test
    void latest_nobodyUsing_hidesMeasurements() {
        mockLatest(device(DeviceLifecycleStatus.PAIRED));

        LatestTelemetryResponse latest = service.getMyLatestTelemetry();

        assertThat(latest.getLatitude()).isNull();
        assertThat(latest.getGpsReady()).isTrue();
        assertThat(latest.getInUseByAnotherAccount()).isFalse();
    }

    @Test
    void myDevice_showsCountsWithoutOtherIdentities() {
        Device device = device(DeviceLifecycleStatus.PAIRED);
        device.startSession(UUID.randomUUID().toString(), UUID.randomUUID().toString(), NOW);
        when(pairingRepository.findByUserIdAndUnpairedAtIsNull(USER_ID)).thenReturn(Optional.of(pairing(device, USER_ID)));
        when(deviceRepository.findById(device.getId())).thenReturn(Optional.of(device));
        when(pairingManager.activePairingCount(device.getId())).thenReturn(3L);

        MyDeviceResponse response = service.getMyDevice();

        assertThat(response.getPairedAccountCount()).isEqualTo(3);
        assertThat(response.getMaxPairings()).isEqualTo(3);
        assertThat(response.isInUseByAnotherAccount()).isTrue();
        assertThat(response.isInUseByMe()).isFalse();
    }

    @Test
    void unpair_onlyRemovesOwnPairing() {
        Device device = device(DeviceLifecycleStatus.PAIRED);
        when(pairingRepository.findByUserIdAndUnpairedAtIsNull(USER_ID)).thenReturn(Optional.of(pairing(device, USER_ID)));

        service.unpairMyDevice();

        verify(pairingManager).unpair(device.getId(), USER_ID, PairingEndReason.USER_REQUEST,
                DeviceHistoryReason.USER_REQUEST, null, USER_ID, DeviceErrorCode.NO_DEVICE_PAIRED);
    }

    @Test
    void pair_invalidFormat_countsFailureWithoutLookup() {
        when(valueOps.increment(FAIL_KEY)).thenReturn(2L);

        // Mã định dạng cũ doan-<MAC> không còn hợp lệ
        assertThatThrownBy(() -> service.pairDevice(request("doan-246f28abcdef")))
                .isInstanceOfSatisfying(AppException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(DeviceErrorCode.DEVICE_PAIRING_FAILED);
                    assertThat(ex.getArgs()).containsExactly(3L);
                });
        verify(deviceRepository, never()).findByDeviceCodeHash(anyString());
        verify(support, never()).saveAndRefreshCache(any());
    }

    @Test
    void pair_unregisteredCode_returnsSameErrorAsInvalidFormat() {
        when(deviceRepository.findByDeviceCodeHash(HASHER.hash(UNREGISTERED_CODE))).thenReturn(Optional.empty());
        when(valueOps.increment(FAIL_KEY)).thenReturn(2L);

        assertThatThrownBy(() -> service.pairDevice(request(UNREGISTERED_CODE)))
                .isInstanceOfSatisfying(AppException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(DeviceErrorCode.DEVICE_PAIRING_FAILED);
                    assertThat(ex.getArgs()).containsExactly(3L);
                });
        verify(redis, never()).delete(FAIL_KEY);
    }

    @Test
    void pair_storedHashMismatch_isRejected() {
        // Phòng thủ: bản ghi trả về có hash khác (ví dụ khóa HMAC đã bị đổi) thì không ghép nối
        Device device = device(DeviceLifecycleStatus.AVAILABLE);
        device.setDeviceCodeHash(HASHER.hash(UNREGISTERED_CODE));
        when(deviceRepository.findByDeviceCodeHash(CODE_HASH)).thenReturn(Optional.of(device));
        when(valueOps.increment(FAIL_KEY)).thenReturn(1L);

        assertErrorCode(() -> service.pairDevice(request(CODE)), DeviceErrorCode.DEVICE_PAIRING_FAILED);
        verify(support, never()).saveAndRefreshCache(any());
    }

    @Test
    void pair_firstFailure_setsLockTtl() {
        when(deviceRepository.findByDeviceCodeHash(anyString())).thenReturn(Optional.empty());
        when(valueOps.increment(FAIL_KEY)).thenReturn(1L);

        assertErrorCode(() -> service.pairDevice(request(UNREGISTERED_CODE)), DeviceErrorCode.DEVICE_PAIRING_FAILED);
        verify(redis).expire(FAIL_KEY, new DeviceProperties().getPairing().getLockDuration());
    }

    @Test
    void pair_fifthFailure_locksPairing() {
        when(deviceRepository.findByDeviceCodeHash(anyString())).thenReturn(Optional.empty());
        when(valueOps.increment(FAIL_KEY)).thenReturn(5L);
        when(redis.getExpire(FAIL_KEY, TimeUnit.SECONDS)).thenReturn(890L);

        assertThatThrownBy(() -> service.pairDevice(request(UNREGISTERED_CODE)))
                .isInstanceOfSatisfying(AppException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(DeviceErrorCode.PAIRING_TOO_MANY_ATTEMPTS);
                    // 890 giây làm tròn lên 15 phút
                    assertThat(ex.getArgs()).containsExactly(15L);
                });
    }

    @Test
    void pair_whenAlreadyLocked_isRejectedBeforeCheckingCode() {
        when(valueOps.get(FAIL_KEY)).thenReturn("5");
        when(redis.getExpire(FAIL_KEY, TimeUnit.SECONDS)).thenReturn(60L);

        // Kể cả mã đúng cũng bị chặn khi đang khóa
        assertErrorCode(() -> service.pairDevice(request(CODE)), DeviceErrorCode.PAIRING_TOO_MANY_ATTEMPTS);
        verify(deviceRepository, never()).findByDeviceCodeHash(anyString());
    }

    private static DeviceProperties properties() {
        DeviceProperties properties = new DeviceProperties();
        properties.setCodeHmacSecret("test-secret-for-device-code-hmac-0123456789abcdef");
        return properties;
    }

    private void mockLatest(Device device) {
        when(pairingRepository.findByUserIdAndUnpairedAtIsNull(USER_ID)).thenReturn(Optional.of(pairing(device, USER_ID)));
        when(deviceRepository.findById(device.getId())).thenReturn(Optional.of(device));
        when(telemetryService.findLatest(device.getId())).thenReturn(LatestTelemetryResponse.builder()
                .deviceCode(CODE)
                .heartRate(140.0)
                .latitude(21.0285)
                .longitude(105.8542)
                .recordedAt(NOW)
                .receivedAt(NOW)
                .build());
    }

    private static DevicePairing pairing(Device device, String userId) {
        return DevicePairing.builder().id(1L).deviceId(device.getId()).userId(userId).pairedAt(NOW).build();
    }

    private static Device device(DeviceLifecycleStatus status) {
        return Device.builder()
                .id(UUID.randomUUID().toString())
                .deviceCode(CODE)
                .deviceCodeHash(CODE_HASH)
                .name("Vòng tay số 01")
                .model("ESP32-MAX30102-NEO-M8N")
                .lifecycleStatus(status)
                .connectionStatus(DeviceConnectionStatus.ONLINE)
                .createdBy(UUID.randomUUID().toString())
                .version(0L)
                .build();
    }

    private static PairDeviceRequest request(String code) {
        return PairDeviceRequest.builder().deviceCode(code).build();
    }

    private static void assertErrorCode(Runnable action, DeviceErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(expected);
    }
}
