package DoAn2026.DeviceService.Service;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Enums.DeviceConnectionStatus;
import DoAn2026.DeviceService.Entity.Device;
import DoAn2026.DeviceService.Entity.DeviceHistory;
import DoAn2026.DeviceService.Enums.DeviceHistoryEventType;
import DoAn2026.DeviceService.Enums.DeviceHistoryReason;
import DoAn2026.DeviceService.Enums.DeviceLifecycleStatus;
import DoAn2026.DeviceService.Event.DeviceEventPublisher;
import DoAn2026.DeviceService.Repository.DeviceHistoryRepository;
import DoAn2026.DeviceService.Repository.DeviceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ConnectionStateServiceTest {

    private static final String ONLINE_SET = RedisKeys.deviceOnlineSet();
    private static final String DEVICE_ID = "11111111-2222-3333-4444-555555555555";
    private static final String OWNER_ID = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee";
    private static final LocalDateTime NOW = TimeUtils.parse("2026-10-30T04:00:00Z");

    @Mock
    private StringRedisTemplate redis;
    @Mock
    private ZSetOperations<String, String> zset;
    @Mock
    private DeviceRepository deviceRepository;
    @Mock
    private DeviceHistoryRepository historyRepository;
    @Mock
    private DeviceEventPublisher eventPublisher;
    @Mock
    private PlatformTransactionManager transactionManager;

    private ConnectionStateService service;

    @BeforeEach
    void setUp() {
        when(redis.opsForZSet()).thenReturn(zset);
        service = new ConnectionStateService(redis, deviceRepository, historyRepository, eventPublisher,
                Clock.fixed(TimeUtils.toInstant(NOW), ZoneOffset.UTC), transactionManager);
    }

    @Test
    void touch_newMember_recordsOnline() {
        when(zset.add(ONLINE_SET, DEVICE_ID.toString(), TimeUtils.toEpochMilli(NOW))).thenReturn(true);
        when(deviceRepository.updateConnectionStatus(DEVICE_ID, DeviceConnectionStatus.ONLINE, NOW)).thenReturn(1);
        when(deviceRepository.findById(DEVICE_ID)).thenReturn(Optional.of(device()));

        service.touch(DEVICE_ID, DeviceHistoryReason.MQTT_CONNECTED);

        ArgumentCaptor<DeviceHistory> history = ArgumentCaptor.forClass(DeviceHistory.class);
        verify(historyRepository).save(history.capture());
        assertThat(history.getValue().getEventType()).isEqualTo(DeviceHistoryEventType.ONLINE);
        assertThat(history.getValue().getUserId()).isEqualTo(OWNER_ID);
        verify(eventPublisher).publishStatusChanged(OWNER_ID, DEVICE_ID, "hth-246f28abcdef",
                DeviceConnectionStatus.ONLINE, DeviceHistoryReason.MQTT_CONNECTED, NOW);
    }

    @Test
    void touch_alreadyOnline_onlyUpdatesScore() {
        when(zset.add(eq(ONLINE_SET), anyString(), anyDouble())).thenReturn(false);

        service.touch(DEVICE_ID, DeviceHistoryReason.MQTT_CONNECTED);

        verify(deviceRepository, never()).updateConnectionStatus(any(), any(), any());
        verify(historyRepository, never()).save(any());
    }

    @Test
    void markOffline_whenZremReturnsZero_recordsNothing() {
        when(zset.score(ONLINE_SET, DEVICE_ID.toString())).thenReturn(null);
        when(zset.remove(ONLINE_SET, DEVICE_ID.toString())).thenReturn(0L);

        service.markOffline(DEVICE_ID, DeviceHistoryReason.HEARTBEAT_TIMEOUT);

        verify(deviceRepository, never()).updateConnectionStatus(any(), any(), any());
        verify(historyRepository, never()).save(any());
    }

    @Test
    void markOffline_usesLastScoreAsLastSeen() {
        long lastSeen = TimeUtils.toEpochMilli(NOW.minusSeconds(20));
        when(zset.score(ONLINE_SET, DEVICE_ID.toString())).thenReturn((double) lastSeen);
        when(zset.remove(ONLINE_SET, DEVICE_ID.toString())).thenReturn(1L);
        when(deviceRepository.updateConnectionStatus(DEVICE_ID, DeviceConnectionStatus.OFFLINE, TimeUtils.fromEpochMilli(lastSeen)))
                .thenReturn(1);
        when(deviceRepository.findById(DEVICE_ID)).thenReturn(Optional.of(device()));

        service.markOffline(DEVICE_ID, DeviceHistoryReason.HEARTBEAT_TIMEOUT);

        verify(eventPublisher).publishStatusChanged(OWNER_ID, DEVICE_ID, "hth-246f28abcdef",
                DeviceConnectionStatus.OFFLINE, DeviceHistoryReason.HEARTBEAT_TIMEOUT, TimeUtils.fromEpochMilli(lastSeen));
    }

    @Test
    void transition_whenUpdateReturnsZero_noHistoryNoEvent() {
        when(zset.add(eq(ONLINE_SET), anyString(), anyDouble())).thenReturn(true);
        when(deviceRepository.updateConnectionStatus(DEVICE_ID, DeviceConnectionStatus.ONLINE, NOW)).thenReturn(0);

        service.touch(DEVICE_ID, DeviceHistoryReason.MQTT_CONNECTED);

        verify(historyRepository, never()).save(any());
        verify(eventPublisher, never()).publishStatusChanged(any(), any(), any(), any(), any(), any());
    }

    private static Device device() {
        return Device.builder()
                .id(DEVICE_ID)
                .deviceCode("hth-246f28abcdef")
                .lifecycleStatus(DeviceLifecycleStatus.PAIRED)
                .activeUserId(OWNER_ID)
                .activeRunId("cccccccc-0000-0000-0000-000000000003")
                .sessionStartedAt(NOW)
                .connectionStatus(DeviceConnectionStatus.ONLINE)
                .build();
    }
}
