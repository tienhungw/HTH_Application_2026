package DoAn2026.DeviceService.Service.Impl;

import DoAn2026.DeviceService.Dto.Request.InternalSessionRequest;
import DoAn2026.DeviceService.Dto.Response.InternalDeviceAnomalyResponse;
import DoAn2026.DeviceService.Dto.Response.InternalUserDeviceResponse;
import DoAn2026.DeviceService.Enums.DeviceHistoryEventType;
import DoAn2026.DeviceService.Enums.DeviceHistoryReason;
import DoAn2026.DeviceService.Mapper.DeviceMapper;
import DoAn2026.DeviceService.Repository.DeviceHistoryRepository;
import DoAn2026.DeviceService.Repository.DevicePairingRepository;
import DoAn2026.DeviceService.Repository.DeviceRepository;
import DoAn2026.DeviceService.Service.ConnectionStateService;
import DoAn2026.DeviceService.Service.InternalDeviceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InternalDeviceServiceImpl implements InternalDeviceService {

    private final DeviceRepository deviceRepository;
    private final DevicePairingRepository pairingRepository;
    private final DeviceHistoryRepository historyRepository;
    private final DevicePairingManager pairingManager;
    private final ConnectionStateService connectionState;

    @Override
    @Transactional(readOnly = true)
    public InternalUserDeviceResponse getUserDevice(String userId) {
        return pairingRepository.findByUserIdAndUnpairedAtIsNull(userId)
                .flatMap(pairing -> deviceRepository.findById(pairing.getDeviceId()))
                .map(device -> DeviceMapper.toInternal(device, connectionState.lastSeenOf(device), userId))
                .orElseGet(() -> DeviceMapper.toInternal(null, null, userId));
    }

    @Override
    @Transactional
    public void acquireSession(String deviceId, InternalSessionRequest request) {
        pairingManager.acquireSession(deviceId, request.getUserId(), request.getRunId());
    }

    @Override
    @Transactional
    public void releaseSession(String deviceId, String runId) {
        pairingManager.releaseSession(deviceId, runId, DeviceHistoryReason.RUN_ENDED);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InternalDeviceAnomalyResponse> findAnomalies(String deviceId, LocalDateTime from, LocalDateTime to) {
        return historyRepository.findByDeviceIdAndEventTypeAndCreatedAtBetweenOrderByCreatedAtAsc(deviceId,
                        DeviceHistoryEventType.LOCATION_ANOMALY, from, to).stream()
                .map(h -> InternalDeviceAnomalyResponse.builder()
                        .detectedAt(h.getCreatedAt())
                        .userId(h.getUserId())
                        .detail(h.getNote())
                        .build())
                .toList();
    }
}
