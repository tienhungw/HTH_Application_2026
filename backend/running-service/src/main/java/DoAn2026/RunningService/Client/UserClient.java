package DoAn2026.RunningService.Client;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.RunningService.Configuration.RunningConfig;
import DoAn2026.RunningService.Exception.RunningErrorCode;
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
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;

/**
 * User Service: cân nặng (tính calo), tuổi, bệnh lý (7C dùng cho cảnh báo nhịp tim).
 */
@Slf4j
@Component
public class UserClient {

    private static final ParameterizedTypeReference<ApiResponse<BodyMetrics>> TYPE = new ParameterizedTypeReference<>() {};

    private final RestClient restClient;
    private final String internalToken;

    public UserClient(@Qualifier(RunningConfig.USER_SERVICE_REST_CLIENT) RestClient restClient,
                      @Value("${app.internal-token:}") String internalToken) {
        this.restClient = restClient;
        this.internalToken = internalToken;
    }

    /**
     * Chưa có hồ sơ sức khỏe (404) hoặc chưa nhập cân nặng -> BODY_METRICS_REQUIRED.
     */
    public BodyMetrics bodyMetrics(String userId) {
        ApiResponse<BodyMetrics> response;
        try {
            response = restClient.get()
                    .uri(ApiConstants.INTERNAL_BASE + "/users/{userId}/body-metrics", userId)
                    .header(ApiConstants.HEADER_INTERNAL_TOKEN, internalToken)
                    .retrieve()
                    .body(TYPE);
        } catch (HttpClientErrorException.NotFound e) {
            throw new AppException(RunningErrorCode.BODY_METRICS_REQUIRED);
        } catch (Exception e) {
            log.warn("User Service unavailable for user {}: {}", userId, e.getMessage());
            throw DeviceClient.unavailable("running.dependency.user");
        }
        BodyMetrics metrics = response == null ? null : response.getResult();
        if (metrics == null || metrics.getWeightKg() == null) {
            throw new AppException(RunningErrorCode.BODY_METRICS_REQUIRED);
        }
        return metrics;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class BodyMetrics {
        private BigDecimal weightKg;
        private Integer age;
        private List<String> conditionCodes;
        // Ngưỡng cảnh báo nhịp tim người dùng tự đặt (bpm); null = tự tính theo tuổi / bệnh tim
        private Integer hrAlertThreshold;
    }
}
