package DoAn2026.SocialService.Client;

import DoAn2026.Common.Utils.Ids;
import DoAn2026.Common.Utils.TextUtils;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.SmsProperties;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * SMS thật qua eSMS.vn, loại tin 8 "Cố định giá rẻ": gửi từ đầu số cố định, không cần brandname.
 * Tài liệu: https://developers.esms.vn/esms-api/ham-gui-tin/tin-sms-co-dinh-gia-re
 *
 * POST /MainService.svc/json/SendMultipleMessage_V4_post_json/, mỗi request một số điện thoại.
 * CodeResult = "100" nghĩa là eSMS đã nhận tin (chưa chắc đã tới máy). Nội dung đã không dấu
 * (SosMessageBuilder) nên không gửi cờ Unicode.
 * Không ném exception: lỗi mạng hoặc eSMS từ chối đều trả success = false để SosServiceImpl ghi sos_deliveries.
 */
@Slf4j
public class EsmsSmsSender implements SmsSender {

    static final String PATH = "/MainService.svc/json/SendMultipleMessage_V4_post_json/";
    static final String SMS_TYPE_FIXED_NUMBER = "8";
    static final String CODE_SUCCESS = "100";

    // Mã lỗi hay gặp, ghi kèm vào sos_deliveries để biết phải sửa gì (bảng đủ: developers.esms.vn/esms-api/bang-ma-loi)
    private static final Map<String, String> HINTS = Map.ofEntries(
            Map.entry("99", "số điện thoại bị chặn trên hệ thống eSMS"),
            Map.entry("101", "sai SMS_API_KEY / SMS_SECRET_KEY"),
            Map.entry("103", "tài khoản eSMS hết tiền"),
            Map.entry("108", "số điện thoại không hợp lệ"),
            Map.entry("118", "loại tin (SmsType) không được hỗ trợ cho tài khoản"),
            Map.entry("124", "RequestId bị trùng trong 24 giờ"),
            Map.entry("140", "IP máy chủ chưa được thêm vào whitelist của eSMS"),
            Map.entry("143", "tài khoản eSMS chưa kích hoạt hoặc bị khóa"),
            Map.entry("163", "mỗi request chỉ được một số điện thoại"),
            Map.entry("201", "nội dung chứa từ khóa bị chặn"));

    private final RestClient restClient;
    private final SmsProperties properties;
    private final ObjectMapper objectMapper;

    public EsmsSmsSender(RestClient restClient, SmsProperties properties, ObjectMapper objectMapper) {
        this.restClient = restClient;
        this.properties = properties;
        this.objectMapper = objectMapper;
        if (!StringUtils.hasText(properties.getApiKey()) || !StringUtils.hasText(properties.getSecretKey())) {
            log.error("SMS_PROVIDER=ESMS but SMS_API_KEY / SMS_SECRET_KEY is empty: every SOS SMS will fail");
        }
        if (properties.isSandbox()) {
            log.warn("eSMS sandbox is on (SMS_SANDBOX=true): requests are accepted but no SMS reaches the phone");
        }
    }

    @Override
    public SmsResult send(String phoneNumber, String content) {
        EsmsRequest request = requestOf(phoneNumber, content);
        try {
            // Đọc chuỗi rồi tự parse: eSMS không phải lúc nào cũng trả Content-Type application/json
            String raw = restClient.post()
                    .uri(PATH)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(objectMapper.writeValueAsString(request))
                    .retrieve()
                    .body(String.class);
            EsmsResponse response = raw == null ? null : objectMapper.readValue(raw, EsmsResponse.class);
            SmsResult result = resultOf(response);
            if (result.isSuccess()) {
                log.info("eSMS accepted SMS to {} (SMSID {})", TextUtils.maskPhone(phoneNumber), result.getProviderMessageId());
            } else {
                log.warn("eSMS rejected SMS to {}: {}", TextUtils.maskPhone(phoneNumber), result.getErrorMessage());
            }
            return result;
        } catch (Exception e) {
            log.warn("eSMS request failed for {}: {}", TextUtils.maskPhone(phoneNumber), e.getMessage());
            return new SmsResult(false, null, "eSMS request failed: " + e.getMessage());
        }
    }

    EsmsRequest requestOf(String phoneNumber, String content) {
        return EsmsRequest.builder()
                .apiKey(properties.getApiKey())
                .secretKey(properties.getSecretKey())
                .phone(normalizePhone(phoneNumber))
                .content(content)
                .smsType(SMS_TYPE_FIXED_NUMBER)
                .sandbox(properties.isSandbox() ? "1" : "0")
                // eSMS chặn RequestId trùng trong 24 giờ: mỗi lần gửi một id mới
                .requestId(Ids.newId())
                .build();
    }

    static SmsResult resultOf(EsmsResponse response) {
        if (response == null || response.getCodeResult() == null) {
            return new SmsResult(false, null, "eSMS returned an empty or invalid response");
        }
        String code = response.getCodeResult();
        if (CODE_SUCCESS.equals(code)) {
            return new SmsResult(true, response.getSmsId(), null);
        }
        String detail = StringUtils.hasText(response.getErrorMessage()) ? response.getErrorMessage() : "";
        String hint = HINTS.get(code);
        String message = "eSMS " + code + (hint == null ? "" : " (" + hint + ")") + (detail.isEmpty() ? "" : ": " + detail);
        return new SmsResult(false, response.getSmsId(), message);
    }

    // eSMS nhận dạng 0xxxxxxxxx; số lưu dạng +84xxxxxxxxx thì đổi về 0xxxxxxxxx
    static String normalizePhone(String phone) {
        String value = phone == null ? "" : phone.replaceAll("[\\s.-]", "");
        if (value.startsWith("+84")) {
            return "0" + value.substring(3);
        }
        return value;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    static class EsmsRequest {
        @JsonProperty("ApiKey")
        private String apiKey;
        @JsonProperty("SecretKey")
        private String secretKey;
        @JsonProperty("Phone")
        private String phone;
        @JsonProperty("Content")
        private String content;
        @JsonProperty("SmsType")
        private String smsType;
        @JsonProperty("Sandbox")
        private String sandbox;
        @JsonProperty("RequestId")
        private String requestId;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class EsmsResponse {
        @JsonProperty("CodeResult")
        private String codeResult;
        @JsonProperty("SMSID")
        private String smsId;
        @JsonProperty("ErrorMessage")
        private String errorMessage;
    }
}
