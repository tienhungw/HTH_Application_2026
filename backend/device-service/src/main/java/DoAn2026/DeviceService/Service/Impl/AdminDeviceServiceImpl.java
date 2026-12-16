package DoAn2026.DeviceService.Service.Impl;

import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.ReasonRequest;
import DoAn2026.Common.Enums.DeviceConnectionStatus;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Exception.FieldValidationException;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Utils.ReasonRules;
import DoAn2026.DeviceService.Client.UserDirectoryClient;
import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.DeviceProperties;
import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.MqttProperties;
import DoAn2026.DeviceService.Dto.Request.CreateDeviceRequest;
import DoAn2026.DeviceService.Dto.Request.DeviceStatusRequest;
import DoAn2026.DeviceService.Dto.Request.ResetCredentialsRequest;
import DoAn2026.DeviceService.Dto.Response.AdminDeviceDetailResponse;
import DoAn2026.DeviceService.Dto.Response.AdminDeviceSummaryResponse;
import DoAn2026.DeviceService.Dto.Response.DeviceCredentialsResponse;
import DoAn2026.DeviceService.Dto.Response.DeviceHistoryResponse;
import DoAn2026.DeviceService.Dto.Response.DeviceStatisticsResponse;
import DoAn2026.DeviceService.Dto.Response.LatestTelemetryResponse;
import DoAn2026.DeviceService.Entity.Device;
import DoAn2026.DeviceService.Entity.DevicePairing;
import DoAn2026.DeviceService.Enums.DeviceHistoryEventType;
import DoAn2026.DeviceService.Enums.DeviceHistoryReason;
import DoAn2026.DeviceService.Enums.DeviceLifecycleStatus;
import DoAn2026.DeviceService.Enums.PairingEndReason;
import DoAn2026.DeviceService.Exception.DeviceErrorCode;
import DoAn2026.DeviceService.Mapper.DeviceMapper;
import DoAn2026.DeviceService.Mqtt.MqttProvisioningService;
import DoAn2026.DeviceService.Repository.DeviceHistoryRepository;
import DoAn2026.DeviceService.Repository.DevicePairingRepository;
import DoAn2026.DeviceService.Repository.DeviceRepository;
import DoAn2026.DeviceService.Repository.DeviceSpecifications;
import DoAn2026.DeviceService.Service.AdminDeviceService;
import DoAn2026.DeviceService.Service.ConnectionStateService;
import DoAn2026.DeviceService.Service.DeviceCodeHasher;
import DoAn2026.DeviceService.Service.TelemetryIngestService;
import DoAn2026.DeviceService.Utils.CredentialGenerator;
import DoAn2026.DeviceService.Utils.DeviceCodeUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminDeviceServiceImpl implements AdminDeviceService {


    private static final String DEFAULT_MODEL = "ESP32-MAX30102-NEO-M8N";
    private static final Map<String, String> SORT_FIELDS = Map.of(
            "createdAt", "createdAt",
            "lastSeenAt", "lastSeenAt",
            "deviceCode", "deviceCode");

    private final DeviceRepository deviceRepository;
    private final DeviceHistoryRepository historyRepository;
    private final DeviceSupport support;
    private final MqttProvisioningService provisioningService;
    private final ConnectionStateService connectionState;
    private final TelemetryIngestService telemetryService;
    private final UserDirectoryClient userDirectory;
    private final DeviceCodeHasher codeHasher;
    private final MqttProperties mqttProperties;
    private final DevicePairingRepository pairingRepository;
    private final DevicePairingManager pairingManager;
    private final DeviceProperties deviceProperties;
    private final MessageTranslator translator;

    /**
     * Tạo tài khoản trên broker trước: broker lỗi thì dừng, database chưa có gì. Lưu database thất bại
     * (kể cả commit lỗi) thì xóa tài khoản vừa tạo để không còn tài khoản mồ côi.
     * Mật khẩu MQTT chỉ trả về một lần, không ghi ra log. Mã thiết bị hth-<MAC> là mã người dùng nhập để
     * ghép nối, database chỉ lưu thêm HMAC của nó (device_code_hash) để xác nhận.
     */
    @Override
    @Transactional
    public DeviceCredentialsResponse createDevice(CreateDeviceRequest request) {
        String deviceCode = DeviceCodeUtils.normalize(request.getDeviceCode());
        // DTO đã kiểm tra định dạng; kiểm tra lại sau chuẩn hóa vì service có thể được gọi không qua controller
        if (!DeviceCodeUtils.isValid(deviceCode)) {
            throw new FieldValidationException("deviceCode", "validation.device_code.invalid");
        }
        if (deviceRepository.existsByDeviceCode(deviceCode)) {
            throw new AppException(DeviceErrorCode.DEVICE_CODE_ALREADY_EXISTS);
        }
        String deviceCodeHash = codeHasher.hash(deviceCode);
        String mqttPassword = CredentialGenerator.newMqttPassword();

        provisioningService.provisionDevice(deviceCode, mqttPassword);
        deprovisionOnRollback(deviceCode);

        Device device;
        try {
            device = deviceRepository.saveAndFlush(Device.builder()
                    .deviceCode(deviceCode)
                    .name(request.getName().trim())
                    .model(StringUtils.hasText(request.getModel()) ? request.getModel().trim() : DEFAULT_MODEL)
                    .firmwareVersion(StringUtils.hasText(request.getFirmwareVersion())
                            ? request.getFirmwareVersion().trim() : null)
                    .deviceCodeHash(deviceCodeHash)
                    .lifecycleStatus(DeviceLifecycleStatus.AVAILABLE)
                    .connectionStatus(DeviceConnectionStatus.OFFLINE)
                    .createdBy(SecurityUtils.getCurrentUserId())
                    .build());
        } catch (DataIntegrityViolationException e) {
            // Hai admin tạo cùng một mã đồng thời: unique ux_devices_code / ux_devices_code_hash chặn lại
            throw new AppException(DeviceErrorCode.DEVICE_CODE_ALREADY_EXISTS);
        }
        log.info("Device {} registered", deviceCode);
        return credentials(device, mqttPassword);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminDeviceSummaryResponse> searchDevices(String keyword, DeviceLifecycleStatus lifecycleStatus,
                                                                  DeviceConnectionStatus connectionStatus,
                                                                  String ownerUserId, int page, int size,
                                                                  String sortBy, String direction) {
        Sort sort = Sort.by("asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC,
                SORT_FIELDS.getOrDefault(sortBy, "createdAt"));
        Specification<Device> spec = Specification.allOf(
                DeviceSpecifications.keyword(keyword),
                DeviceSpecifications.lifecycleStatus(lifecycleStatus),
                DeviceSpecifications.connectionStatus(connectionStatus),
                DeviceSpecifications.owner(ownerUserId));
        Page<Device> devices = deviceRepository.findAll(spec, PageRequest.of(page, size, sort));

        // Một lệnh Redis và một lời gọi User Service cho cả trang, không gọi theo từng dòng
        Map<String, java.time.LocalDateTime> lastSeen = connectionState.lastSeenOf(devices.getContent());
        List<String> deviceIds = devices.getContent().stream().map(Device::getId).toList();
        Map<String, List<DevicePairing>> pairings = deviceIds.isEmpty() ? Map.of()
                : pairingRepository.findActiveByDeviceIds(deviceIds).stream()
                .collect(Collectors.groupingBy(DevicePairing::getDeviceId));
        Set<String> owners = pairings.values().stream()
                .map(list -> list.get(0).getUserId())
                .collect(Collectors.toSet());
        Map<String, String> ownerNames = userDirectory.findDisplayNames(owners);
        return PageResponse.from(devices.map(device -> {
            List<DevicePairing> active = pairings.getOrDefault(device.getId(), List.of());
            DevicePairing first = active.isEmpty() ? null : active.get(0);
            return DeviceMapper.toAdminSummary(device, lastSeen.get(device.getId()), first,
                    first == null ? null : ownerNames.get(first.getUserId()), active.size());
        }));
    }

    @Override
    @Transactional(readOnly = true)
    public AdminDeviceDetailResponse getDevice(String deviceId) {
        return detail(support.load(deviceId));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<DeviceHistoryResponse> getDeviceHistory(String deviceId, DeviceHistoryEventType eventType,
                                                                     int page, int size) {
        support.load(deviceId);
        Page<DeviceHistoryResponse> result = (eventType == null
                ? historyRepository.findByDeviceIdOrderByCreatedAtDesc(deviceId, DeviceSupport.newestFirst(page, size))
                : historyRepository.findByDeviceIdAndEventTypeOrderByCreatedAtDesc(deviceId, eventType,
                        DeviceSupport.newestFirst(page, size)))
                .map(DeviceMapper::toAdminHistory);
        return PageResponse.from(result);
    }

    @Override
    @Transactional(readOnly = true)
    public DeviceStatisticsResponse getStatistics() {
        Map<DeviceLifecycleStatus, Long> byLifecycle = deviceRepository.countByLifecycle().stream()
                .collect(Collectors.toMap(DeviceRepository.LifecycleCount::getStatus, DeviceRepository.LifecycleCount::getTotal));
        Map<DeviceConnectionStatus, Long> byConnection = deviceRepository.countByConnection().stream()
                .collect(Collectors.toMap(DeviceRepository.ConnectionCount::getStatus, DeviceRepository.ConnectionCount::getTotal));

        long available = byLifecycle.getOrDefault(DeviceLifecycleStatus.AVAILABLE, 0L);
        long paired = byLifecycle.getOrDefault(DeviceLifecycleStatus.PAIRED, 0L);
        long disabled = byLifecycle.getOrDefault(DeviceLifecycleStatus.DISABLED, 0L);
        long total = available + paired + disabled;
        long online = byConnection.getOrDefault(DeviceConnectionStatus.ONLINE, 0L);
        long active = total - disabled;
        // Chỉ tính trên thiết bị không bị vô hiệu: thiết bị đã ngừng sử dụng không thể online
        long activeOnline = deviceRepository.countByLifecycleStatusNotAndConnectionStatus(
                DeviceLifecycleStatus.DISABLED, DeviceConnectionStatus.ONLINE);
        BigDecimal onlineRate = active == 0
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.valueOf(activeOnline * 100.0 / active).setScale(2, RoundingMode.HALF_UP);

        return DeviceStatisticsResponse.builder()
                .totalDevices(total)
                .availableDevices(available)
                .pairedDevices(paired)
                .disabledDevices(disabled)
                .onlineDevices(online)
                .offlineDevices(byConnection.getOrDefault(DeviceConnectionStatus.OFFLINE, 0L))
                .pairedOnlineDevices(deviceRepository.countByLifecycleStatusAndConnectionStatus(
                        DeviceLifecycleStatus.PAIRED, DeviceConnectionStatus.ONLINE))
                .onlineRate(onlineRate)
                .multiPairedDevices(pairingRepository.countDevicesWithAtLeast(2))
                .build();
    }

    @Override
    @Transactional
    public AdminDeviceDetailResponse unpair(String deviceId, String userId, ReasonRequest request) {
        return userId == null ? unpairAll(deviceId, request) : unpairAccount(deviceId, userId, request);
    }

    @Override
    @Transactional
    public AdminDeviceDetailResponse changeStatus(String deviceId, DeviceStatusRequest request) {
        return switch (request.getAction()) {
            case DISABLE -> disableDevice(deviceId, ReasonRules.require(request.getReason()));
            case ENABLE -> enableDevice(deviceId, request.getReason());
        };
    }

    private AdminDeviceDetailResponse unpairAll(String deviceId, ReasonRequest request) {
        Device device = support.lock(deviceId);
        int removed = pairingManager.unpairAll(device, PairingEndReason.ADMIN_REQUEST, DeviceHistoryReason.ADMIN_REQUEST,
                request.getReason().trim(), SecurityUtils.getCurrentUserId());
        if (removed == 0) {
            throw new AppException(DeviceErrorCode.DEVICE_NOT_PAIRED);
        }
        device = support.saveAndRefreshCache(device);
        return detail(device);
    }

    private AdminDeviceDetailResponse unpairAccount(String deviceId, String userId, ReasonRequest request) {
        Device device = pairingManager.unpair(deviceId, userId, PairingEndReason.ADMIN_REQUEST,
                DeviceHistoryReason.ADMIN_REQUEST, request.getReason().trim(), SecurityUtils.getCurrentUserId(),
                DeviceErrorCode.PAIRING_NOT_FOUND);
        return detail(device);
    }

    /**
     * Ngắt thiết bị trên broker trước (thiết bị bị đá khỏi broker ngay, không đăng nhập lại được),
     * chuyển OFFLINE khi chủ cũ vẫn còn gắn để Running Service của người đó nhận được event, rồi mới gỡ chủ.
     */
    private AdminDeviceDetailResponse disableDevice(String deviceId, String reason) {
        Device device = support.lock(deviceId);
        if (device.getLifecycleStatus() == DeviceLifecycleStatus.DISABLED) {
            throw new AppException(DeviceErrorCode.DEVICE_ALREADY_DISABLED);
        }
        String adminId = SecurityUtils.getCurrentUserId();

        provisioningService.disableDevice(device.getDeviceCode());
        // Báo OFFLINE trước khi gỡ để người đang dùng (Running Service) nhận được event
        connectionState.forceOffline(device, DeviceHistoryReason.ADMIN_REQUEST);

        // Bản cũ gỡ chủ khi vô hiệu hóa: nay gỡ mọi ghép và kết thúc phiên sử dụng; bật lại thì người dùng ghép lại
        pairingManager.unpairAll(device, PairingEndReason.DEVICE_DISABLED, DeviceHistoryReason.DEVICE_DISABLED, reason,
                adminId);
        device.disable();
        device.setConnectionStatus(DeviceConnectionStatus.OFFLINE);
        device = support.saveAndRefreshCache(device);
        support.record(device, null, DeviceHistoryEventType.DISABLED, DeviceHistoryReason.ADMIN_REQUEST, reason, adminId);
        return detail(device);
    }

    private AdminDeviceDetailResponse enableDevice(String deviceId, String reasonText) {
        Device device = support.load(deviceId);
        if (device.getLifecycleStatus() != DeviceLifecycleStatus.DISABLED) {
            throw new AppException(DeviceErrorCode.DEVICE_NOT_DISABLED);
        }
        provisioningService.enableDevice(device.getDeviceCode());
        device.enable();
        device = support.saveAndRefreshCache(device);
        String note = StringUtils.hasText(reasonText) ? reasonText.trim() : null;
        support.record(device, null, DeviceHistoryEventType.ENABLED, DeviceHistoryReason.ADMIN_REQUEST,
                note, SecurityUtils.getCurrentUserId());
        return detail(device);
    }

    /**
     * Chỉ còn mật khẩu MQTT để cấp lại: mã thiết bị là địa chỉ MAC, không đổi được. Không gỡ chủ hiện tại;
     * thiết bị bị broker ngắt và phải nạp lại firmware với mật khẩu mới.
     */
    @Override
    @Transactional
    public DeviceCredentialsResponse resetCredentials(String deviceId, ResetCredentialsRequest request) {
        if (request == null || !Boolean.TRUE.equals(request.getResetMqttPassword())) {
            throw new AppException(DeviceErrorCode.NOTHING_TO_RESET);
        }
        Device device = support.load(deviceId);
        String mqttPassword = CredentialGenerator.newMqttPassword();
        provisioningService.resetPassword(device.getDeviceCode(), mqttPassword);
        log.info("MQTT password of device {} reset", device.getDeviceCode());
        return credentials(device, mqttPassword);
    }

    private AdminDeviceDetailResponse detail(Device device) {
        List<DevicePairing> pairings = pairingRepository.findByDeviceIdAndUnpairedAtIsNullOrderByPairedAtAsc(device.getId());
        Set<String> users = pairings.stream().map(DevicePairing::getUserId)
                .collect(Collectors.toCollection(java.util.HashSet::new));
        if (device.getActiveUserId() != null) {
            users.add(device.getActiveUserId());
        }
        Map<String, String> names = users.isEmpty() ? Map.of() : userDirectory.findDisplayNames(users);
        LatestTelemetryResponse latest = telemetryService.findLatest(device.getId());
        if (latest != null) {
            latest.setConnectionStatus(device.getConnectionStatus());
            latest.setGpsReady(latest.getLatitude() != null && latest.getLongitude() != null);
            latest.setHeartRateReady(latest.getHeartRate() != null);
        }
        return DeviceMapper.toAdminDetail(device, connectionState.lastSeenOf(device), pairings, names,
                deviceProperties.getMaxPairingsPerDevice(), latest);
    }

    private DeviceCredentialsResponse credentials(Device device, String mqttPassword) {
        DeviceCredentialsResponse.MqttConnectionInfo mqtt = mqttPassword == null ? null
                : DeviceCredentialsResponse.MqttConnectionInfo.builder()
                .host(mqttProperties.getPublicHost())
                .port(mqttProperties.getPublicPort())
                .tls(mqttProperties.isPublicTls())
                .clientId(device.getDeviceCode())
                .username(device.getDeviceCode())
                .password(mqttPassword)
                .telemetryTopic(DeviceCodeUtils.telemetryTopic(device.getDeviceCode()))
                .statusTopic(DeviceCodeUtils.statusTopic(device.getDeviceCode()))
                .build();
        return DeviceCredentialsResponse.builder()
                .deviceId(device.getId())
                .deviceCode(device.getDeviceCode())
                .name(device.getName())
                .mqtt(mqtt)
                .warning(translator.get("device.credentials.warning"))
                .build();
    }

    private void deprovisionOnRollback(String deviceCode) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    return;
                }
                try {
                    provisioningService.deprovisionDevice(deviceCode);
                    log.info("Rolled back MQTT account of device {}", deviceCode);
                } catch (Exception e) {
                    log.error("Failed to roll back MQTT account of device {}: {}", deviceCode, e.getMessage());
                }
            }
        });
    }
}
