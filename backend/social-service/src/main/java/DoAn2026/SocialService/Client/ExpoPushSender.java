package DoAn2026.SocialService.Client;

import DoAn2026.SocialService.Configuration.SocialServiceProperties.PushProperties;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Expo Push API (app React Native dùng Expo): POST https://exp.host/--/api/v2/push/send với mảng tối đa
 * 100 tin. Phản hồi trả kết quả theo đúng thứ tự gửi; token báo DeviceNotRegistered thì xóa.
 * Lỗi mạng chỉ log WARN, không thử lại: push là kênh phụ, thông báo vẫn có trong app.
 */
@Slf4j
public class ExpoPushSender implements PushSender {

    static final String PATH = "/--/api/v2/push/send";
    static final int MAX_BATCH = 100;
    static final String DEVICE_NOT_REGISTERED = "DeviceNotRegistered";

    private final RestClient restClient;
    private final PushProperties properties;
    private final ObjectMapper objectMapper;

    public ExpoPushSender(RestClient restClient, PushProperties properties, ObjectMapper objectMapper) {
        this.restClient = restClient;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public List<String> send(List<PushMessage> messages) {
        List<String> invalidTokens = new ArrayList<>();
        for (int from = 0; from < messages.size(); from += MAX_BATCH) {
            List<PushMessage> batch = messages.subList(from, Math.min(from + MAX_BATCH, messages.size()));
            invalidTokens.addAll(sendBatch(batch));
        }
        return invalidTokens;
    }

    private List<String> sendBatch(List<PushMessage> batch) {
        List<ExpoMessage> body = batch.stream().map(m -> ExpoMessage.builder()
                .to(m.getToken())
                .title(m.getTitle())
                .body(m.getBody())
                .data(m.getData())
                .sound("default")
                .priority("high")
                .channelId("default")
                .build()).toList();
        try {
            ExpoResponse response = restClient.post()
                    .uri(PATH)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .headers(headers -> {
                        if (StringUtils.hasText(properties.getExpoAccessToken())) {
                            headers.set(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getExpoAccessToken());
                        }
                    })
                    .body(objectMapper.writeValueAsString(body))
                    .retrieve()
                    .body(ExpoResponse.class);
            return invalidTokensOf(batch, response);
        } catch (Exception e) {
            log.warn("Expo push request failed for {} message(s): {}", batch.size(), e.getMessage());
            return List.of();
        }
    }

    static List<String> invalidTokensOf(List<PushMessage> batch, ExpoResponse response) {
        List<String> invalid = new ArrayList<>();
        if (response == null || response.getData() == null) {
            return invalid;
        }
        for (int i = 0; i < response.getData().size() && i < batch.size(); i++) {
            ExpoTicket ticket = response.getData().get(i);
            if (ticket.getDetails() != null && DEVICE_NOT_REGISTERED.equals(ticket.getDetails().get("error"))) {
                invalid.add(batch.get(i).getToken());
            }
        }
        return invalid;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    static class ExpoMessage {
        private String to;
        private String title;
        private String body;
        private Map<String, String> data;
        private String sound;
        private String priority;
        private String channelId;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class ExpoResponse {
        private List<ExpoTicket> data;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class ExpoTicket {
        // ok | error
        private String status;
        private String id;
        private String message;
        private Map<String, Object> details;
    }
}
