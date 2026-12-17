package DoAn2026.DeviceService.Mqtt;

import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.MqttProperties;
import DoAn2026.DeviceService.Exception.DeviceErrorCode;
import DoAn2026.DeviceService.Utils.DeviceCodeUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttAsyncClient;
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Quản lý tài khoản MQTT của thiết bị qua plugin Dynamic Security: publish {"commands":[...]} vào
 * $CONTROL/dynamic-security/v1, broker trả kết quả kèm đúng correlationData trên .../response.
 * Broker áp dụng ngay nên admin thêm thiết bị lúc hệ thống đang chạy mà không phải khởi động lại.
 */
@Slf4j
@Service
public class MqttProvisioningService implements MqttCallbackExtended {

    static final String CONTROL_TOPIC = "$CONTROL/dynamic-security/v1";
    static final String RESPONSE_TOPIC = CONTROL_TOPIC + "/response";
    static final String INGEST_ROLE = "device-ingest";
    private static final String ALREADY_EXISTS = "already exists";
    private static final String NOT_FOUND = "not found";
    private static final int KEEP_ALIVE_SECONDS = 20;

    private final MqttProperties properties;
    private final ObjectMapper objectMapper;
    private final Map<String, CompletableFuture<DynsecResponse.Result>> pending = new ConcurrentHashMap<>();

    private volatile MqttAsyncClient client;

    public MqttProvisioningService(MqttProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public synchronized void connect() throws MqttException {
        if (!properties.isAdminConfigured()) {
            throw new IllegalStateException("MQTT_ADMIN_USERNAME / MQTT_ADMIN_PASSWORD are not configured");
        }
        if (client != null && client.isConnected()) {
            return;
        }
        if (client == null) {
            client = new MqttAsyncClient(properties.getBrokerUrl(),
                    "device-service-admin-" + randomSuffix(), new MemoryPersistence());
            client.setCallback(this);
        }
        client.connect(connectOptions(properties.getAdminUsername(), properties.getAdminPassword()))
                .waitForCompletion(properties.getCommandTimeout().toMillis());
        client.subscribe(RESPONSE_TOPIC, 1).waitForCompletion(properties.getCommandTimeout().toMillis());
        log.info("Connected to MQTT broker as admin");
    }

    public boolean isConnected() {
        MqttAsyncClient current = client;
        return current != null && current.isConnected();
    }

    /**
     * Tạo role chỉ được publish vào topic của chính thiết bị, và client có clientid = mã thiết bị:
     * tài khoản chỉ đăng nhập được với đúng client id đó, lộ mật khẩu cũng không giả được thiết bị khác.
     */
    public void provisionDevice(String deviceCode, String password) {
        List<DynsecResponse.Result> results = executeRaw(buildProvisionCommands(deviceCode, password));
        if (results.stream().anyMatch(r -> r.getError() != null)) {
            // Thường do lần tạo trước thất bại giữa chừng để lại tài khoản mồ côi (database chưa có thiết bị này)
            log.warn("Provisioning {} failed ({}), removing leftovers and retrying once", deviceCode, errorsOf(results));
            deprovisionDevice(deviceCode);
            ensureSuccess(executeRaw(buildProvisionCommands(deviceCode, password)), false);
        }
        log.info("Provisioned MQTT account for device {}", deviceCode);
    }

    // Dùng để hoàn tác khi lưu database thất bại; tài khoản hoặc role không tồn tại coi như thành công
    public void deprovisionDevice(String deviceCode) {
        ensureSuccess(executeRaw(List.of(
                DynsecCommand.builder().command(DynsecCommand.DELETE_CLIENT).username(deviceCode).build(),
                DynsecCommand.builder().command(DynsecCommand.DELETE_ROLE).rolename(deviceRole(deviceCode)).build())),
                true);
    }

    // Broker ngắt kết nối thiết bị ngay và từ chối đăng nhập cho tới khi bật lại
    public void disableDevice(String deviceCode) {
        ensureSuccess(executeRaw(List.of(
                DynsecCommand.builder().command(DynsecCommand.DISABLE_CLIENT).username(deviceCode).build())), false);
    }

    public void enableDevice(String deviceCode) {
        ensureSuccess(executeRaw(List.of(
                DynsecCommand.builder().command(DynsecCommand.ENABLE_CLIENT).username(deviceCode).build())), false);
    }

    // Đổi mật khẩu rồi tắt/bật lại client để ngắt phiên hiện tại, buộc firmware đăng nhập lại bằng mật khẩu mới
    public void resetPassword(String deviceCode, String newPassword) {
        ensureSuccess(executeRaw(List.of(
                DynsecCommand.builder().command(DynsecCommand.SET_CLIENT_PASSWORD)
                        .username(deviceCode).password(newPassword).build(),
                DynsecCommand.builder().command(DynsecCommand.DISABLE_CLIENT).username(deviceCode).build(),
                DynsecCommand.builder().command(DynsecCommand.ENABLE_CLIENT).username(deviceCode).build())), false);
    }

    /**
     * Tài khoản device-service dùng để subscribe dữ liệu mọi thiết bị. Gọi mỗi lần khởi động, idempotent:
     * chưa có thì tạo, có rồi thì đặt lại mật khẩu theo biến môi trường.
     */
    public void ensureIngestAccount() {
        String username = properties.getIngestUsername();
        if (properties.getIngestPassword() == null || properties.getIngestPassword().isBlank()) {
            throw new IllegalStateException("MQTT_INGEST_PASSWORD is not configured");
        }
        DynsecResponse.Result existing = executeRaw(List.of(
                DynsecCommand.builder().command(DynsecCommand.GET_CLIENT).username(username).build())).get(0);
        if (existing.getError() == null) {
            ensureSuccess(executeRaw(List.of(DynsecCommand.builder().command(DynsecCommand.SET_CLIENT_PASSWORD)
                    .username(username).password(properties.getIngestPassword()).build())), false);
            log.info("MQTT ingest account {} already exists, password synchronised", username);
            return;
        }
        ensureSuccess(executeRaw(List.of(DynsecCommand.builder()
                .command(DynsecCommand.CREATE_ROLE)
                .rolename(INGEST_ROLE)
                .acls(List.of(
                        acl(DynsecCommand.Acl.SUBSCRIBE_PATTERN, "devices/+/" + DeviceCodeUtils.TELEMETRY_SUFFIX),
                        acl(DynsecCommand.Acl.SUBSCRIBE_PATTERN, "devices/+/" + DeviceCodeUtils.STATUS_SUFFIX)))
                .build())), true);
        ensureSuccess(executeRaw(List.of(DynsecCommand.builder()
                .command(DynsecCommand.CREATE_CLIENT)
                .username(username)
                .password(properties.getIngestPassword())
                .roles(List.of(new DynsecCommand.RoleRef(INGEST_ROLE)))
                .build())), false);
        log.info("Created MQTT ingest account {}", username);
    }

    List<DynsecCommand> buildProvisionCommands(String deviceCode, String password) {
        String role = deviceRole(deviceCode);
        return List.of(
                DynsecCommand.builder()
                        .command(DynsecCommand.CREATE_ROLE)
                        .rolename(role)
                        .acls(List.of(
                                acl(DynsecCommand.Acl.PUBLISH_CLIENT_SEND, DeviceCodeUtils.telemetryTopic(deviceCode)),
                                acl(DynsecCommand.Acl.PUBLISH_CLIENT_SEND, DeviceCodeUtils.statusTopic(deviceCode))))
                        .build(),
                DynsecCommand.builder()
                        .command(DynsecCommand.CREATE_CLIENT)
                        .username(deviceCode)
                        .clientid(deviceCode)
                        .password(password)
                        .roles(List.of(new DynsecCommand.RoleRef(role)))
                        .build());
    }

    /**
     * Gửi một message nhiều lệnh và chờ đủ phản hồi trong app.mqtt.command-timeout.
     * Không bao giờ ghi nội dung lệnh ra log vì có mật khẩu.
     */
    List<DynsecResponse.Result> executeRaw(List<DynsecCommand> commands) {
        MqttAsyncClient current = client;
        if (current == null || !current.isConnected()) {
            log.error("Cannot send dynamic-security commands: not connected to MQTT broker as admin");
            throw new AppException(DeviceErrorCode.MQTT_PROVISIONING_FAILED);
        }
        List<String> correlationIds = new ArrayList<>(commands.size());
        List<CompletableFuture<DynsecResponse.Result>> futures = new ArrayList<>(commands.size());
        for (DynsecCommand command : commands) {
            String correlationId = Ids.newId();
            command.setCorrelationData(correlationId);
            CompletableFuture<DynsecResponse.Result> future = new CompletableFuture<>();
            pending.put(correlationId, future);
            correlationIds.add(correlationId);
            futures.add(future);
        }
        try {
            MqttMessage message = new MqttMessage(objectMapper.writeValueAsBytes(new DynsecRequest(commands)));
            message.setQos(1);
            current.publish(CONTROL_TOPIC, message);
            CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
                    .get(properties.getCommandTimeout().toMillis(), TimeUnit.MILLISECONDS);
            return futures.stream().map(CompletableFuture::join).toList();
        } catch (TimeoutException e) {
            log.error("Dynamic-security commands {} timed out after {}", commandNames(commands), properties.getCommandTimeout());
            throw new AppException(DeviceErrorCode.MQTT_PROVISIONING_FAILED);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AppException(DeviceErrorCode.MQTT_PROVISIONING_FAILED);
        } catch (Exception e) {
            log.error("Failed to send dynamic-security commands {}: {}", commandNames(commands), e.getMessage());
            throw new AppException(DeviceErrorCode.MQTT_PROVISIONING_FAILED);
        } finally {
            correlationIds.forEach(pending::remove);
        }
    }

    // Chạy trên thread callback của Paho: chỉ hoàn thành future, không làm gì nặng
    void handleResponse(byte[] payload) {
        try {
            DynsecResponse response = objectMapper.readValue(payload, DynsecResponse.class);
            if (response.getResponses() == null) {
                return;
            }
            for (DynsecResponse.Result result : response.getResponses()) {
                CompletableFuture<DynsecResponse.Result> future =
                        result.getCorrelationData() == null ? null : pending.remove(result.getCorrelationData());
                if (future != null) {
                    future.complete(result);
                }
            }
        } catch (Exception e) {
            log.warn("Invalid dynamic-security response: {}", e.getMessage());
        }
    }

    // Package-private để test thay client giả
    void setClient(MqttAsyncClient client) {
        this.client = client;
    }

    private void ensureSuccess(List<DynsecResponse.Result> results, boolean tolerateMissingOrExisting) {
        for (DynsecResponse.Result result : results) {
            String error = result.getError();
            if (error == null) {
                continue;
            }
            String lower = error.toLowerCase();
            if (tolerateMissingOrExisting && (lower.contains(NOT_FOUND) || lower.contains(ALREADY_EXISTS))) {
                continue;
            }
            log.error("Dynamic-security command {} failed: {}", result.getCommand(), error);
            throw new AppException(DeviceErrorCode.MQTT_PROVISIONING_FAILED);
        }
    }

    @Override
    public void connectComplete(boolean reconnect, String serverURI) {
        if (!reconnect) {
            return;
        }
        // cleanSession = true làm mất subscription sau khi kết nối lại
        try {
            client.subscribe(RESPONSE_TOPIC, 1);
            log.info("Reconnected to MQTT broker as admin");
        } catch (MqttException e) {
            log.error("Failed to resubscribe to {}: {}", RESPONSE_TOPIC, e.getMessage());
        }
    }

    @Override
    public void connectionLost(Throwable cause) {
        log.warn("Lost admin connection to MQTT broker: {}", cause == null ? "unknown" : cause.getMessage());
    }

    @Override
    public void messageArrived(String topic, MqttMessage message) {
        if (RESPONSE_TOPIC.equals(topic)) {
            handleResponse(message.getPayload());
        }
    }

    @Override
    public void deliveryComplete(IMqttDeliveryToken token) {
        // Không cần xử lý: kết quả lấy từ topic response
    }

    @PreDestroy
    public void shutdown() {
        closeQuietly(client);
    }

    static MqttConnectOptions connectOptions(String username, String password) {
        MqttConnectOptions options = new MqttConnectOptions();
        options.setUserName(username);
        options.setPassword(password.toCharArray());
        options.setAutomaticReconnect(true);
        options.setCleanSession(true);
        options.setKeepAliveInterval(KEEP_ALIVE_SECONDS);
        options.setConnectionTimeout(10);
        options.setMqttVersion(MqttConnectOptions.MQTT_VERSION_3_1_1);
        return options;
    }

    static String randomSuffix() {
        String alphabet = "abcdefghijklmnopqrstuvwxyz0123456789";
        SecureRandom random = new SecureRandom();
        StringBuilder suffix = new StringBuilder(6);
        for (int i = 0; i < 6; i++) {
            suffix.append(alphabet.charAt(random.nextInt(alphabet.length())));
        }
        return suffix.toString();
    }

    static void closeQuietly(MqttAsyncClient mqttClient) {
        if (mqttClient == null) {
            return;
        }
        try {
            if (mqttClient.isConnected()) {
                mqttClient.disconnect().waitForCompletion(2_000);
            }
            mqttClient.close();
        } catch (MqttException e) {
            log.debug("Error while closing MQTT client: {}", e.getMessage());
        }
    }

    private static String deviceRole(String deviceCode) {
        return "device-" + deviceCode;
    }

    private static DynsecCommand.Acl acl(String type, String topic) {
        return new DynsecCommand.Acl(type, topic, true);
    }

    private static List<String> commandNames(List<DynsecCommand> commands) {
        return commands.stream().map(DynsecCommand::getCommand).toList();
    }

    private static List<String> errorsOf(List<DynsecResponse.Result> results) {
        return results.stream().map(DynsecResponse.Result::getError).filter(e -> e != null).toList();
    }
}
