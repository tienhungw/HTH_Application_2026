package DoAn2026.DeviceService.Service;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Event.Payload.DevicePayloads.TelemetryReceivedPayload;
import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.DeviceProperties;
import DoAn2026.DeviceService.Enums.DeviceHistoryReason;
import DoAn2026.DeviceService.Enums.DeviceLifecycleStatus;
import DoAn2026.DeviceService.Event.DeviceEventPublisher;
import DoAn2026.DeviceService.Repository.DeviceRepository;
import DoAn2026.DeviceService.Service.DeviceBindingCache.DeviceBinding;
import DoAn2026.DeviceService.Utils.DeviceCodeUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TelemetryIngestServiceTest {

    private static final String CODE = "hth-246f28abcdef";
    private static final String DEVICE_ID = "11111111-2222-3333-4444-555555555555";
    private static final String OWNER_ID = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee";
    private static final LocalDateTime NOW = TimeUtils.parse("2026-10-30T04:00:00Z");

    @Mock
    private DeviceBindingCache bindingCache;
    @Mock
    private ConnectionStateService connectionState;
    @Mock
    private DeviceEventPublisher eventPublisher;
    @Mock
    private DeviceRepository deviceRepository;
    @Mock
    private StringRedisTemplate redis;
    @Mock
    private ValueOperations<String, String> valueOps;

    private final LocationIntegrityService locationIntegrity = org.mockito.Mockito.mock(LocationIntegrityService.class);
    private TelemetryIngestService service;

    @BeforeEach
    void setUp() {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        when(redis.opsForValue()).thenReturn(valueOps);
        service = new TelemetryIngestService(bindingCache, connectionState, eventPublisher, deviceRepository, redis,
                mapper, new DeviceProperties(), Clock.fixed(TimeUtils.toInstant(NOW), ZoneOffset.UTC), locationIntegrity);
    }

    @Test
    void heartRateOutOfRange_isNull_butGpsStillPublished() {
        paired();

        handle("{\"timestamp\":\"2026-10-30T03:59:58Z\",\"avg_bpm\":310,\"latitude\":21.0285,\"longitude\":105.8542}");

        TelemetryReceivedPayload payload = publishedPayload();
        assertThat(payload.getHeartRate()).isNull();
        assertThat(payload.getLatitude()).isEqualTo(21.0285);
        assertThat(payload.getLongitude()).isEqualTo(105.8542);
        assertThat(payload.getRecordedAt()).isEqualTo(TimeUtils.parse("2026-10-30T03:59:58Z"));
    }

    @Test
    void zeroZeroCoordinates_areTreatedAsNoGps() {
        paired();

        handle("{\"avg_bpm\":72.5,\"latitude\":0,\"longitude\":0}");

        TelemetryReceivedPayload payload = publishedPayload();
        assertThat(payload.getHeartRate()).isEqualTo(72.5);
        assertThat(payload.getLatitude()).isNull();
        assertThat(payload.getLongitude()).isNull();
    }

    @Test
    void noHeartRateAndNoGps_onlyTouches() {
        paired();

        handle("{\"avg_bpm\":null,\"latitude\":null,\"longitude\":null}");

        verify(connectionState).touch(DEVICE_ID, DeviceHistoryReason.MQTT_CONNECTED);
        verify(eventPublisher, never()).publishTelemetry(any());
        verify(valueOps, never()).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void unpairedDevice_storesLatestButDoesNotPublish() {
        when(bindingCache.find(CODE)).thenReturn(new DeviceBinding(DEVICE_ID, DeviceLifecycleStatus.AVAILABLE, null, null));

        handle("{\"avg_bpm\":80}");

        verify(valueOps).set(anyString(), anyString(), any(Duration.class));
        verify(eventPublisher, never()).publishTelemetry(any());
    }

    @Test
    void gpsFix_isCheckedForImpossibleTravel_evenWithoutRun() {
        when(bindingCache.find(CODE)).thenReturn(new DeviceBinding(DEVICE_ID, DeviceLifecycleStatus.PAIRED, null, null));

        handle("{\"timestamp\":\"2026-10-30T03:59:58Z\",\"latitude\":21.0285,\"longitude\":105.8542}");

        verify(locationIntegrity).onFix(any(), eq(CODE), eq(21.0285), eq(105.8542), any());
    }

    @Test
    void pairedButNobodyRunning_storesLatestButDoesNotPublish() {
        // Nhiều tài khoản ghép nhưng không ai đang dùng: bản tin không thuộc về ai (Running Service cũng bỏ qua)
        when(bindingCache.find(CODE)).thenReturn(new DeviceBinding(DEVICE_ID, DeviceLifecycleStatus.PAIRED, null, null));

        handle("{\"avg_bpm\":80,\"latitude\":21.0285,\"longitude\":105.8542}");

        verify(valueOps).set(anyString(), anyString(), any(Duration.class));
        verify(eventPublisher, never()).publishTelemetry(any());
    }

    @Test
    void publishedPayload_belongsToActiveUser() {
        paired();

        handle("{\"avg_bpm\":95}");

        TelemetryReceivedPayload payload = publishedPayload();
        // DeviceEventPublisher dùng userId làm key Kafka
        assertThat(payload.getUserId()).isEqualTo(OWNER_ID);
        assertThat(payload.getDeviceId()).isEqualTo(DEVICE_ID);
        assertThat(payload.getReceivedAt()).isEqualTo(NOW);
    }

    @Test
    void timestampSkewedMoreThanFiveMinutes_usesReceivedTime() {
        paired();

        handle("{\"timestamp\":\"2026-10-30T03:50:00Z\",\"avg_bpm\":95}");

        assertThat(publishedPayload().getRecordedAt()).isEqualTo(NOW);
    }

    @Test
    void disabledDevice_isIgnored() {
        when(bindingCache.find(CODE)).thenReturn(new DeviceBinding(DEVICE_ID, DeviceLifecycleStatus.DISABLED, null, null));

        handle("{\"avg_bpm\":95}");

        verify(connectionState, never()).touch(any(), any());
    }

    @Test
    void lastWillStatus_marksOffline() {
        paired();

        service.handle(DeviceCodeUtils.parseTopic("devices/" + CODE + "/status"),
                "{\"status\":\"OFFLINE\"}".getBytes(StandardCharsets.UTF_8));

        verify(connectionState).markOffline(DEVICE_ID, DeviceHistoryReason.LAST_WILL);
    }

    @Test
    void invalidJson_isIgnoredWithoutError() {
        paired();

        handle("{not json");

        verify(connectionState, never()).touch(any(), any());
    }

    // Thiết bị đang ghép và OWNER_ID đang dùng (giữ cho một buổi chạy)
    private void paired() {
        when(bindingCache.find(CODE)).thenReturn(new DeviceBinding(DEVICE_ID, DeviceLifecycleStatus.PAIRED, OWNER_ID,
                UUID.randomUUID().toString()));
    }

    private void handle(String json) {
        service.handle(DeviceCodeUtils.parseTopic("devices/" + CODE + "/telemetry"), json.getBytes(StandardCharsets.UTF_8));
    }

    private TelemetryReceivedPayload publishedPayload() {
        ArgumentCaptor<TelemetryReceivedPayload> captor = ArgumentCaptor.forClass(TelemetryReceivedPayload.class);
        verify(eventPublisher).publishTelemetry(captor.capture());
        return captor.getValue();
    }
}
