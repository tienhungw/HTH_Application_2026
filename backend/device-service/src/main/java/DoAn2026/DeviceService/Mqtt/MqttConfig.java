package DoAn2026.DeviceService.Mqtt;

import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.MqttProperties;
import DoAn2026.DeviceService.Configuration.DeviceServiceProperties;
import DoAn2026.DeviceService.Service.ConnectionStateService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Khởi động MQTT theo thứ tự: kết nối admin -> đảm bảo tài khoản ingest -> đối soát trạng thái -> kết nối ingest.
 * Chạy ở thread nền và thử lại mỗi 5 giây: broker chưa sẵn sàng thì service vẫn khởi động, API không phụ thuộc
 * MQTT (ghép nối, xem lịch sử) vẫn dùng được.
 */
@Slf4j
@Configuration
public class MqttConfig {

    private static final long RETRY_DELAY_MILLIS = 5_000;

    @Bean
    public ApplicationRunner mqttStartupRunner(MqttProperties properties,
                                               MqttProvisioningService provisioningService,
                                               ConnectionStateService connectionState,
                                               MqttInboundListener inboundListener) {
        return args -> {
            if (!properties.isAdminConfigured()) {
                log.error("MQTT_ADMIN_USERNAME / MQTT_ADMIN_PASSWORD are not set: devices cannot be created, "
                        + "disabled or reset; only the ingest connection will be attempted");
            }
            Thread thread = new Thread(() -> startWithRetry(properties, provisioningService, connectionState, inboundListener),
                    "mqtt-startup");
            thread.setDaemon(true);
            thread.start();
        };
    }

    // Health "mqtt": DOWN khi thiếu tài khoản admin hoặc một trong hai kết nối chưa sẵn sàng
    @Bean("mqtt")
    public HealthIndicator mqttHealthIndicator(MqttProperties properties,
                                               MqttProvisioningService provisioningService,
                                               MqttInboundListener inboundListener) {
        return () -> {
            if (!properties.isAdminConfigured()) {
                return Health.down().withDetail("reason", "MQTT admin credentials are not configured").build();
            }
            Health.Builder builder = provisioningService.isConnected() && inboundListener.isConnected()
                    ? Health.up() : Health.down();
            return builder
                    .withDetail("admin", provisioningService.isConnected())
                    .withDetail("ingest", inboundListener.isConnected())
                    .build();
        };
    }

    private static void startWithRetry(MqttProperties properties,
                                       MqttProvisioningService provisioningService,
                                       ConnectionStateService connectionState,
                                       MqttInboundListener inboundListener) {
        boolean provisioned = false;
        boolean reconciled = false;
        while (!Thread.currentThread().isInterrupted()) {
            try {
                if (properties.isAdminConfigured() && !provisioned) {
                    provisioningService.connect();
                    provisioningService.ensureIngestAccount();
                    provisioned = true;
                }
                if (!reconciled) {
                    connectionState.reconcileOnStartup();
                    reconciled = true;
                }
                inboundListener.connect();
                log.info("MQTT startup completed");
                return;
            } catch (Exception e) {
                log.warn("MQTT broker not ready ({}), retrying in {} ms", e.getMessage(), RETRY_DELAY_MILLIS);
                try {
                    Thread.sleep(RETRY_DELAY_MILLIS);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }
}
