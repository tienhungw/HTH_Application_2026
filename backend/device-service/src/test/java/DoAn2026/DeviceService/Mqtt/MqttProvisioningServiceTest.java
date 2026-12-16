package DoAn2026.DeviceService.Mqtt;

import DoAn2026.Common.Exception.AppException;
import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.MqttProperties;
import DoAn2026.DeviceService.Exception.DeviceErrorCode;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.eclipse.paho.client.mqttv3.MqttAsyncClient;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MqttProvisioningServiceTest {

    private static final String CODE = "hth-246f28abcdef";

    @Mock
    private MqttAsyncClient client;

    private final ObjectMapper mapper = new ObjectMapper();
    private MqttProvisioningService service;

    @BeforeEach
    void setUp() {
        MqttProperties properties = new MqttProperties();
        properties.setBrokerUrl("tcp://localhost:1883");
        properties.setAdminUsername("mqtt-admin");
        properties.setAdminPassword("secret");
        properties.setCommandTimeout(Duration.ofMillis(300));
        service = new MqttProvisioningService(properties, mapper);
        service.setClient(client);
        when(client.isConnected()).thenReturn(true);
    }

    @Test
    void provisionDevice_sendsRoleWithTwoAclsAndClientBoundToItsCode() throws Exception {
        AtomicReference<JsonNode> sent = new AtomicReference<>();
        replyWith(null, sent);

        service.provisionDevice(CODE, "mqtt-password");

        JsonNode commands = sent.get().get("commands");
        assertThat(commands).hasSize(2);

        JsonNode role = commands.get(0);
        assertThat(role.get("command").asText()).isEqualTo("createRole");
        assertThat(role.get("rolename").asText()).isEqualTo("device-" + CODE);
        assertThat(role.get("acls")).hasSize(2);
        assertThat(role.get("acls").get(0).get("acltype").asText()).isEqualTo("publishClientSend");
        assertThat(role.get("acls").get(0).get("topic").asText()).isEqualTo("devices/" + CODE + "/telemetry");
        assertThat(role.get("acls").get(1).get("topic").asText()).isEqualTo("devices/" + CODE + "/status");
        assertThat(role.get("acls").get(0).get("allow").asBoolean()).isTrue();

        JsonNode client = commands.get(1);
        assertThat(client.get("command").asText()).isEqualTo("createClient");
        assertThat(client.get("username").asText()).isEqualTo(CODE);
        assertThat(client.get("clientid").asText()).isEqualTo(CODE);
        assertThat(client.get("roles").get(0).get("rolename").asText()).isEqualTo("device-" + CODE);
        // Mỗi lệnh có correlationData riêng để ghép với phản hồi
        assertThat(role.get("correlationData").asText()).isNotEqualTo(client.get("correlationData").asText());
    }

    @Test
    void responseWithError_throwsProvisioningFailed() throws Exception {
        replyWith("Client not found", new AtomicReference<>());

        assertThatThrownBy(() -> service.disableDevice(CODE))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(DeviceErrorCode.MQTT_PROVISIONING_FAILED);
    }

    @Test
    void noResponseWithinTimeout_throwsProvisioningFailed() {
        assertThatThrownBy(() -> service.enableDevice(CODE))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(DeviceErrorCode.MQTT_PROVISIONING_FAILED);
    }

    @Test
    void notConnected_throwsProvisioningFailed() {
        when(client.isConnected()).thenReturn(false);

        assertThatThrownBy(() -> service.provisionDevice(CODE, "pw"))
                .isInstanceOf(AppException.class);
    }

    // Giả lập broker: trả mỗi lệnh một kết quả với đúng correlationData nhận được
    private void replyWith(String error, AtomicReference<JsonNode> sent) throws Exception {
        doAnswer(invocation -> {
            MqttMessage message = invocation.getArgument(1);
            JsonNode request = mapper.readTree(message.getPayload());
            sent.set(request);
            ObjectNode response = mapper.createObjectNode();
            ArrayNode responses = response.putArray("responses");
            for (JsonNode command : request.get("commands")) {
                ObjectNode result = responses.addObject();
                result.put("command", command.get("command").asText());
                result.put("correlationData", command.get("correlationData").asText());
                if (error != null) {
                    result.put("error", error);
                }
            }
            service.handleResponse(mapper.writeValueAsBytes(response));
            return null;
        }).when(client).publish(eq(MqttProvisioningService.CONTROL_TOPIC), any(MqttMessage.class));
    }
}
