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
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * Route Service (Python): tuyến đã gợi ý và ghi nhận tuyến được chọn (nhãn cho mô hình xếp hạng ở 7D).
 */
@Slf4j
@Component
public class RouteClient {

    private static final ParameterizedTypeReference<ApiResponse<RouteInfo>> TYPE = new ParameterizedTypeReference<>() {};

    private final RestClient restClient;
    private final String internalToken;

    public RouteClient(@Qualifier(RunningConfig.ROUTE_SERVICE_REST_CLIENT) RestClient restClient,
                       @Value("${app.internal-token:}") String internalToken) {
        this.restClient = restClient;
        this.internalToken = internalToken;
    }

    public RouteInfo getRoute(String routeId) {
        ApiResponse<RouteInfo> response;
        try {
            response = restClient.get()
                    .uri(ApiConstants.INTERNAL_BASE + "/routes/{routeId}", routeId)
                    .header(ApiConstants.HEADER_INTERNAL_TOKEN, internalToken)
                    .retrieve()
                    .body(TYPE);
        } catch (HttpClientErrorException.NotFound e) {
            throw new AppException(RunningErrorCode.ROUTE_NOT_FOUND);
        } catch (Exception e) {
            log.warn("Route Service unavailable for route {}: {}", routeId, e.getMessage());
            throw DeviceClient.unavailable("running.dependency.route");
        }
        if (response == null || response.getResult() == null) {
            throw new AppException(RunningErrorCode.ROUTE_NOT_FOUND);
        }
        return response.getResult();
    }

    /**
     * Gọi sau commit, ở pool riêng: lỗi chỉ ghi log, không làm hỏng việc bắt đầu chạy.
     * Route chấp nhận gọi lại cùng runId nên gửi lại an toàn.
     */
    @Async(RunningConfig.INTEGRATION_EXECUTOR)
    public void recordSelection(String routeId, String runId, String userId) {
        try {
            restClient.post()
                    .uri(ApiConstants.INTERNAL_BASE + "/routes/{routeId}/selections", routeId)
                    .header(ApiConstants.HEADER_INTERNAL_TOKEN, internalToken)
                    .body(Map.of("runId", runId, "userId", userId))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            log.warn("Failed to record route selection (route {}, run {}): {}", routeId, runId, e.getMessage());
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class RouteInfo {
        private String routeId;
        private String requestId;
        private String routeType;
        private double distanceM;
        private Map<String, Object> geometry;
        private Point startPoint;
        private Point endPoint;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Point {
        private double lat;
        private double lng;
    }
}
