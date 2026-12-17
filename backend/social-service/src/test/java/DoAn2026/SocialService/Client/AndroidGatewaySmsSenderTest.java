package DoAn2026.SocialService.Client;

import DoAn2026.SocialService.Client.SmsSender.SmsResult;
import DoAn2026.SocialService.Configuration.SocialConfig;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.SmsProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Chạy với HTTP server thật thay cho điện thoại và sender do SocialConfig tạo: HttpURLConnection xử lý 401 khác mock.
 */
class AndroidGatewaySmsSenderTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private HttpServer phone;
    private int status = 202;
    private String responseBody = "{\"id\":\"msg-1\",\"state\":\"Pending\",\"recipients\":[]}";
    private int pollStatus = 200;
    private String pollBody = "{\"id\":\"msg-1\",\"state\":\"Sent\"}";
    private String pollLine;
    private String requestLine;
    private String authorization;
    private String requestBody;

    @BeforeEach
    void startPhone() throws Exception {
        phone = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        phone.createContext("/", exchange -> {
            if ("GET".equals(exchange.getRequestMethod())) {
                pollLine = "GET " + exchange.getRequestURI();
                byte[] state = pollBody.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(pollStatus, state.length);
                exchange.getResponseBody().write(state);
                exchange.close();
                return;
            }
            requestLine = exchange.getRequestMethod() + " " + exchange.getRequestURI();
            authorization = exchange.getRequestHeaders().getFirst("Authorization");
            requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] body = responseBody.getBytes(StandardCharsets.UTF_8);
            if (status == 401) {
                exchange.getResponseHeaders().add("WWW-Authenticate", "Basic realm=\"sms\"");
            }
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        phone.start();
    }

    @AfterEach
    void stopPhone() {
        phone.stop(0);
    }

    private SmsProperties properties() {
        SmsProperties p = new SmsProperties();
        p.setProvider("android_gateway");
        // Không có http://, có / cuối: như khi chép địa chỉ từ app
        p.setGatewayUrl("127.0.0.1:" + phone.getAddress().getPort() + "/");
        p.setGatewayUsername("sms");
        p.setGatewayPassword("secret");
        p.setGatewayStatusWait(Duration.ofMillis(700));
        return p;
    }

    private SmsResult send(SmsProperties properties) {
        SmsSender sender = new SocialConfig().smsSender(properties, objectMapper);
        assertThat(sender).isInstanceOf(AndroidGatewaySmsSender.class);
        return sender.send("0912345678", "[VataS] An can tro giup");
    }

    @Test
    void send_postsTextMessageWithBasicAuth_andReturnsId() throws Exception {
        SmsResult result = send(properties());

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getProviderMessageId()).isEqualTo("msg-1");
        assertThat(requestLine).isEqualTo("POST /message");
        assertThat(authorization).isEqualTo("Basic "
                + Base64.getEncoder().encodeToString("sms:secret".getBytes(StandardCharsets.UTF_8)));
        JsonNode body = objectMapper.readTree(requestBody);
        assertThat(body.at("/textMessage/text").asText()).isEqualTo("[VataS] An can tro giup");
        assertThat(body.at("/phoneNumbers/0").asText()).isEqualTo("+84912345678");
        assertThat(body.get("phoneNumbers")).hasSize(1);
        assertThat(body.has("simNumber")).isFalse();
        assertThat(pollLine).isEqualTo("GET /message/msg-1");
    }

    @Test
    void send_usesConfiguredSim() throws Exception {
        SmsProperties properties = properties();
        properties.setGatewaySim(2);

        send(properties);

        assertThat(objectMapper.readTree(requestBody).get("simNumber").asInt()).isEqualTo(2);
    }

    @Test
    void send_phoneAcceptsThenFails_returnsFailureWithReason() {
        pollBody = "{\"id\":\"msg-1\",\"state\":\"Failed\",\"recipients\":[{\"error\":\"RESULT_ERROR_GENERIC_FAILURE\"}]}";

        SmsResult result = send(properties());

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage()).contains("msg-1").contains("RESULT_ERROR_GENERIC_FAILURE");
    }

    @ParameterizedTest
    @CsvSource({"200, Pending", "500, Pending"})
    void send_resultStillUnknown_keepsAccepted(int code, String state) {
        pollStatus = code;
        pollBody = "{\"id\":\"msg-1\",\"state\":\"" + state + "\"}";

        assertThat(send(properties()).isSuccess()).isTrue();
    }

    @Test
    void send_wrongPassword_returnsFailureWithHint() {
        status = 401;
        responseBody = "";

        SmsResult result = send(properties());

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage())
                .isEqualTo("SMS gateway: HTTP 401 (sai SMS_GATEWAY_USERNAME / SMS_GATEWAY_PASSWORD)");
    }

    @Test
    void send_serverError_returnsFailure() {
        status = 500;

        assertThat(send(properties()).getErrorMessage()).isEqualTo("SMS gateway: HTTP 500");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "{\"id\":\"msg-1\",\"state\":\"Failed\"}",
            "{\"state\":\"Pending\"}",
            "<html>wifi login</html>"})
    void send_failedStateOrInvalidResponse_isFailure(String body) {
        responseBody = body;

        SmsResult result = send(properties());

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage()).startsWith("SMS gateway: ");
    }

    @Test
    void send_phoneUnreachable_returnsFailureInsteadOfThrowing() {
        SmsProperties properties = properties();
        phone.stop(0);

        SmsResult result = send(properties);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage()).contains("không kết nối được điện thoại");
    }

    @Test
    void send_notConfigured_returnsFailureWithoutCallingPhone() {
        SmsProperties properties = new SmsProperties();
        properties.setProvider(SmsProperties.PROVIDER_ANDROID_GATEWAY);

        SmsResult result = send(properties);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage()).contains("chưa cấu hình SMS_GATEWAY_URL");
        assertThat(requestLine).isNull();
    }

    @ParameterizedTest
    @CsvSource({"0912345678, +84912345678", "84912345678, +84912345678", "+84 912.345-678, +84912345678"})
    void normalizePhone_returnsInternationalFormat(String input, String expected) {
        assertThat(AndroidGatewaySmsSender.normalizePhone(input)).isEqualTo(expected);
    }
}
