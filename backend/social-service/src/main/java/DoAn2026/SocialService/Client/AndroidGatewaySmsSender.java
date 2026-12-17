package DoAn2026.SocialService.Client;

import DoAn2026.Common.Utils.TextUtils;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.SmsProperties;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.HttpRetryException;
import java.time.Duration;
import java.util.List;
import java.util.Set;

/**
 * SMS thật gửi bằng SIM của một điện thoại Android chạy app "SMS Gateway for Android" ở chế độ Local Server.
 * Dùng khi demo: không cần brandname, nhưng điện thoại phải bật và backend phải gọi được tới IP của nó.
 * Tài liệu: https://docs.sms-gate.app/getting-started/local-server/
 *
 * POST {SMS_GATEWAY_URL}/message, Basic auth. Response chỉ cho biết điện thoại đã nhận lệnh (Pending); SIM hết tiền
 * hay mất sóng thì vài giây sau mới báo Failed, nên hỏi lại GET /message/{id} tối đa gatewayStatusWait.
 * Hết thời gian mà chưa rõ kết quả thì coi là đã nhận lệnh, không gửi lại để tránh trùng tin.
 * Không ném exception: mọi lỗi đều trả success = false để SosServiceImpl ghi sos_deliveries.
 */
@Slf4j
public class AndroidGatewaySmsSender implements SmsSender {

    static final String PATH = "/message";
    static final String STATE_FAILED = "Failed";
    private static final Set<String> FINAL_STATES = Set.of("Sent", "Delivered", STATE_FAILED, "Cancelled");
    private static final Duration POLL_INTERVAL = Duration.ofMillis(500);

    private final RestClient restClient;
    private final SmsProperties properties;
    private final ObjectMapper objectMapper;

    public AndroidGatewaySmsSender(RestClient restClient, SmsProperties properties, ObjectMapper objectMapper) {
        this.restClient = restClient;
        this.properties = properties;
        this.objectMapper = objectMapper;
        if (!isConfigured()) {
            log.error("SMS_PROVIDER=ANDROID_GATEWAY but SMS_GATEWAY_URL / SMS_GATEWAY_USERNAME / SMS_GATEWAY_PASSWORD "
                    + "is empty: every SOS SMS will fail");
        }
    }

    @Override
    public SmsResult send(String phoneNumber, String content) {
        if (!isConfigured()) {
            return failure(phoneNumber, "chưa cấu hình SMS_GATEWAY_URL / SMS_GATEWAY_USERNAME / SMS_GATEWAY_PASSWORD");
        }
        try {
            GatewayRequest request = new GatewayRequest(new TextMessage(content),
                    List.of(normalizePhone(phoneNumber)), properties.getGatewaySim());
            String raw = restClient.post()
                    .uri(PATH)
                    .headers(h -> h.setBasicAuth(properties.getGatewayUsername(), properties.getGatewayPassword()))
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(objectMapper.writeValueAsString(request))
                    .retrieve()
                    .body(String.class);
            GatewayResponse response = raw == null ? null : objectMapper.readValue(raw, GatewayResponse.class);
            if (response == null || !StringUtils.hasText(response.getId())) {
                return failure(phoneNumber, "response rỗng hoặc không có id");
            }
            response = awaitResult(response);
            if (STATE_FAILED.equals(response.getState()) || "Cancelled".equals(response.getState())) {
                return failure(phoneNumber, "điện thoại không gửi được (id " + response.getId() + "), kiểm tra SIM: "
                        + response.firstError());
            }
            log.info("SMS gateway accepted SMS to {} (id {}, state {})",
                    TextUtils.maskPhone(phoneNumber), response.getId(), response.getState());
            return new SmsResult(true, response.getId(), null);
        } catch (RestClientResponseException e) {
            return failure(phoneNumber, httpError(e.getStatusCode().value()));
        } catch (ResourceAccessException e) {
            // HttpURLConnection báo 401 của request có body bằng HttpRetryException thay vì trả response
            if (e.getCause() instanceof HttpRetryException retry) {
                return failure(phoneNumber, httpError(retry.responseCode()));
            }
            return failure(phoneNumber, "không kết nối được điện thoại, kiểm tra IP, Wi-Fi và Local Server: " + e.getMessage());
        } catch (Exception e) {
            return failure(phoneNumber, e.getMessage());
        }
    }

    // Lỗi khi hỏi trạng thái không phải lỗi gửi: điện thoại đã nhận lệnh, trả về trạng thái biết được gần nhất
    private GatewayResponse awaitResult(GatewayResponse accepted) {
        GatewayResponse latest = accepted;
        long deadline = System.nanoTime() + properties.getGatewayStatusWait().toNanos();
        try {
            while (!FINAL_STATES.contains(String.valueOf(latest.getState())) && System.nanoTime() < deadline) {
                Thread.sleep(POLL_INTERVAL.toMillis());
                String raw = restClient.get()
                        .uri(PATH + "/{id}", accepted.getId())
                        .headers(h -> h.setBasicAuth(properties.getGatewayUsername(), properties.getGatewayPassword()))
                        .retrieve()
                        .body(String.class);
                GatewayResponse current = raw == null ? null : objectMapper.readValue(raw, GatewayResponse.class);
                if (current == null || !accepted.getId().equals(current.getId())) {
                    break;
                }
                latest = current;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.warn("Cannot read state of SMS {} from the phone: {}", accepted.getId(), e.getMessage());
        }
        return latest;
    }

    private boolean isConfigured() {
        return StringUtils.hasText(properties.getGatewayUrl())
                && StringUtils.hasText(properties.getGatewayUsername())
                && StringUtils.hasText(properties.getGatewayPassword());
    }

    private static SmsResult failure(String phoneNumber, String reason) {
        log.warn("SMS gateway failed for {}: {}", TextUtils.maskPhone(phoneNumber), reason);
        return new SmsResult(false, null, "SMS gateway: " + reason);
    }

    private static String httpError(int status) {
        return "HTTP " + status + (status == 401 ? " (sai SMS_GATEWAY_USERNAME / SMS_GATEWAY_PASSWORD)" : "");
    }

    // App hiện địa chỉ dạng 192.168.1.50:8080: thiếu http:// thì thêm vào, bỏ dấu / ở cuối
    public static String normalizeBaseUrl(String url) {
        if (!StringUtils.hasText(url)) {
            return "";
        }
        String value = url.trim().replaceAll("/+$", "");
        return value.contains("://") ? value : "http://" + value;
    }

    // App cần dạng quốc tế: 0xxxxxxxxx hoặc 84xxxxxxxxx đổi thành +84xxxxxxxxx
    static String normalizePhone(String phone) {
        String value = phone == null ? "" : phone.replaceAll("[\\s.()-]", "");
        if (value.startsWith("0")) {
            return "+84" + value.substring(1);
        }
        return value.startsWith("84") ? "+" + value : value;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    static class GatewayRequest {
        private TextMessage textMessage;
        private List<String> phoneNumbers;
        // null: app tự chọn SIM
        private Integer simNumber;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    static class TextMessage {
        private String text;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class GatewayResponse {
        private String id;
        private String state;
        private List<Recipient> recipients;

        String firstError() {
            return recipients == null ? "không rõ lý do" : recipients.stream()
                    .map(Recipient::getError).filter(StringUtils::hasText).findFirst().orElse("không rõ lý do");
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class Recipient {
        private String error;
    }
}
