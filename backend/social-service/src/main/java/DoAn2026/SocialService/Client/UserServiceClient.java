package DoAn2026.SocialService.Client;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.SocialService.Configuration.SocialConfig;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.Optional;

/**
 * Gọi API nội bộ của User Service. Liên hệ khẩn cấp không lưu ở Social: chỉ lấy đúng lúc gửi SOS,
 * vì đây là dữ liệu nhạy cảm và người dùng có thể đổi bất cứ lúc nào.
 */
@Service
public class UserServiceClient {

    private static final ParameterizedTypeReference<ApiResponse<EmergencyContactInfo>> CONTACT_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient restClient;
    private final String internalToken;

    public UserServiceClient(@Qualifier(SocialConfig.USER_SERVICE_REST_CLIENT) RestClient restClient,
                             @Value("${app.internal-token:}") String internalToken) {
        this.restClient = restClient;
        this.internalToken = internalToken;
    }

    /**
     * @return rỗng nếu người dùng chưa có liên hệ mặc định (404)
     * @throws org.springframework.web.client.RestClientException lỗi mạng/5xx: listener SOS ném ra để Kafka thử lại
     */
    public Optional<EmergencyContactInfo> findDefaultEmergencyContact(String userId) {
        try {
            ApiResponse<EmergencyContactInfo> response = restClient.get()
                    .uri(ApiConstants.INTERNAL_BASE + "/users/{userId}/default-emergency-contact", userId)
                    .header(ApiConstants.HEADER_INTERNAL_TOKEN, internalToken)
                    .retrieve()
                    .body(CONTACT_TYPE);
            return Optional.ofNullable(response == null ? null : response.getResult());
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class EmergencyContactInfo {
        private String contactName;
        private String phoneNumber;
    }
}
