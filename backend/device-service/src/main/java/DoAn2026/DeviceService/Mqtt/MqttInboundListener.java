package DoAn2026.DeviceService.Mqtt;

import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.MqttProperties;
import DoAn2026.DeviceService.Service.TelemetryIngestService;
import DoAn2026.DeviceService.Utils.DeviceCodeUtils.TopicRef;
import DoAn2026.DeviceService.Utils.DeviceCodeUtils;
import DoAn2026.DeviceService.Utils.StripedExecutor;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttAsyncClient;
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Kết nối "ingest" nhận dữ liệu của mọi thiết bị. Paho chỉ có một thread callback: xử lý chậm ở đây
 * sẽ làm nghẽn và mất bản tin, nên callback chỉ tách mã thiết bị rồi đẩy sang StripedExecutor.
 */
@Slf4j
@Component
public class MqttInboundListener implements MqttCallbackExtended {

    private static final String TELEMETRY_FILTER = "devices/+/" + DeviceCodeUtils.TELEMETRY_SUFFIX;
    private static final String STATUS_FILTER = "devices/+/" + DeviceCodeUtils.STATUS_SUFFIX;
    private static final long DROP_WARN_INTERVAL_MILLIS = 10_000;

    private final MqttProperties properties;
    private final StripedExecutor ingestExecutor;
    private final TelemetryIngestService ingestService;
    private final Counter droppedCounter;
    private final AtomicLong droppedSinceWarn = new AtomicLong();
    private final AtomicLong lastDropWarnAt = new AtomicLong();

    private volatile MqttAsyncClient client;

    public MqttInboundListener(MqttProperties properties,
                               StripedExecutor ingestExecutor,
                               TelemetryIngestService ingestService,
                               MeterRegistry meterRegistry) {
        this.properties = properties;
        this.ingestExecutor = ingestExecutor;
        this.ingestService = ingestService;
        this.droppedCounter = Counter.builder("device.telemetry.dropped")
                .description("Bản tin MQTT bị bỏ vì hàng đợi xử lý đã đầy")
                .register(meterRegistry);
    }

    public synchronized void connect() throws MqttException {
        if (client != null && client.isConnected()) {
            return;
        }
        if (client == null) {
            client = new MqttAsyncClient(properties.getBrokerUrl(),
                    "device-service-ingest-" + randomSuffix(), new MemoryPersistence());
            client.setCallback(this);
        }
        MqttConnectOptions options = new MqttConnectOptions();
        options.setUserName(properties.getIngestUsername());
        options.setPassword(properties.getIngestPassword() == null ? new char[0] : properties.getIngestPassword().toCharArray());
        options.setAutomaticReconnect(true);
        options.setCleanSession(true);
        options.setKeepAliveInterval(20);
        options.setConnectionTimeout(10);
        options.setMqttVersion(MqttConnectOptions.MQTT_VERSION_3_1_1);
        client.connect(options).waitForCompletion(properties.getCommandTimeout().toMillis());
        subscribe();
        log.info("Connected to MQTT broker as {}, listening on {} and {}",
                properties.getIngestUsername(), TELEMETRY_FILTER, STATUS_FILTER);
    }

    public boolean isConnected() {
        MqttAsyncClient current = client;
        return current != null && current.isConnected();
    }

    // Telemetry QoS 0 (mất một điểm cũng không sao, 2 giây sau có điểm mới); status QoS 1 (không được mất Last Will)
    private void subscribe() throws MqttException {
        client.subscribe(new String[]{TELEMETRY_FILTER, STATUS_FILTER}, new int[]{0, 1});
    }

    @Override
    public void connectComplete(boolean reconnect, String serverURI) {
        if (!reconnect) {
            return;
        }
        // cleanSession = true làm mất subscription sau khi kết nối lại
        try {
            subscribe();
            log.info("Reconnected to MQTT broker as {}", properties.getIngestUsername());
        } catch (MqttException e) {
            log.error("Failed to resubscribe device topics: {}", e.getMessage());
        }
    }

    @Override
    public void messageArrived(String topic, MqttMessage message) {
        TopicRef ref = DeviceCodeUtils.parseTopic(topic);
        if (ref == null) {
            return;
        }
        byte[] payload = message.getPayload();
        if (!ingestExecutor.submit(ref.getDeviceCode(), () -> ingestService.handle(ref, payload))) {
            onDropped();
        }
    }

    // Log WARN tối đa 10 giây một lần để log không bị ngập khi quá tải
    private void onDropped() {
        droppedCounter.increment();
        long dropped = droppedSinceWarn.incrementAndGet();
        long now = System.currentTimeMillis();
        long last = lastDropWarnAt.get();
        if (now - last >= DROP_WARN_INTERVAL_MILLIS && lastDropWarnAt.compareAndSet(last, now)) {
            droppedSinceWarn.addAndGet(-dropped);
            log.warn("MQTT ingest queue is full: dropped {} message(s) in the last {} ms", dropped, DROP_WARN_INTERVAL_MILLIS);
        }
    }

    @Override
    public void connectionLost(Throwable cause) {
        log.warn("Lost ingest connection to MQTT broker: {}", cause == null ? "unknown" : cause.getMessage());
    }

    @Override
    public void deliveryComplete(IMqttDeliveryToken token) {
        // Kết nối này chỉ nhận, không publish
    }

    @PreDestroy
    public void shutdown() {
        MqttAsyncClient current = client;
        if (current == null) {
            return;
        }
        try {
            if (current.isConnected()) {
                current.disconnect().waitForCompletion(2_000);
            }
            current.close();
        } catch (MqttException e) {
            log.debug("Error while closing ingest MQTT client: {}", e.getMessage());
        }
    }

    private static String randomSuffix() {
        String alphabet = "abcdefghijklmnopqrstuvwxyz0123456789";
        SecureRandom random = new SecureRandom();
        StringBuilder suffix = new StringBuilder(6);
        for (int i = 0; i < 6; i++) {
            suffix.append(alphabet.charAt(random.nextInt(alphabet.length())));
        }
        return suffix.toString();
    }
}
