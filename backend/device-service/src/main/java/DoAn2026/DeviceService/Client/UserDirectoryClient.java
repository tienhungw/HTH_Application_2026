package DoAn2026.DeviceService.Client;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.DeviceService.Configuration.DeviceConfig;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Lấy tên người dùng từ User Service (POST /internal/users/summaries) để admin thấy ai đang giữ thiết bị.
 * Lỗi hoặc hết giờ thì trả map rỗng: tên chủ thiết bị khi đó là null, API của admin vẫn chạy.
 */
@Slf4j
@Service
public class UserDirectoryClient {

    private static final String SUMMARIES_PATH = ApiConstants.INTERNAL_BASE + "/users/summaries";
    private static final ParameterizedTypeReference<ApiResponse<List<UserSummary>>> RESPONSE_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient restClient;
    private final String internalToken;

    public UserDirectoryClient(@Qualifier(DeviceConfig.USER_SERVICE_REST_CLIENT) RestClient restClient,
                               @Value("${app.internal-token:}") String internalToken) {
        this.restClient = restClient;
        this.internalToken = internalToken;
    }

    public Map<String, String> findDisplayNames(Collection<String> userIds) {
        List<String> ids = userIds.stream().filter(Objects::nonNull).distinct().toList();
        Map<String, String> names = new HashMap<>();
        if (ids.isEmpty()) {
            return names;
        }
        try {
            ApiResponse<List<UserSummary>> response = restClient.post()
                    .uri(SUMMARIES_PATH)
                    .header(ApiConstants.HEADER_INTERNAL_TOKEN, internalToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("userIds", ids))
                    .retrieve()
                    .body(RESPONSE_TYPE);
            if (response != null && response.getResult() != null) {
                response.getResult().forEach(summary -> names.put(summary.getUserId(), summary.getDisplayName()));
            }
        } catch (Exception e) {
            log.warn("Cannot load owner names from user-service: {}", e.getMessage());
        }
        return names;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class UserSummary {
        private String userId;
        private String displayName;
    }
}
