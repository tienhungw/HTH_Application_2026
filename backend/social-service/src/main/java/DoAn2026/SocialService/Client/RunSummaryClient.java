package DoAn2026.SocialService.Client;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.SocialService.Configuration.SocialConfig;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.RunningServiceClientProperties;
import DoAn2026.SocialService.Entity.RouteSnapshot;
import DoAn2026.SocialService.Exception.SocialErrorCode;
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
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.LocalDateTime;

/**
 * Lấy tóm tắt buổi chạy để chia sẻ trong chat. Hợp đồng Running Service phải làm đúng:
 * GET /internal/runs/{runId}/share-summary?requesterId=... trả runId, ownerId, distanceMeters, durationSeconds,
 * averagePaceSecondsPerKm, startedAt, polyline; chỉ chủ buổi chạy mới lấy được (người khác: 403 hoặc 404).
 * Tắt bằng app.running-service.enabled=false cho tới khi Running Service xong.
 */
@Slf4j
@Service
public class RunSummaryClient {

    private static final ParameterizedTypeReference<ApiResponse<RunShareSummary>> SUMMARY_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient restClient;
    private final RunningServiceClientProperties properties;
    private final String internalToken;

    public RunSummaryClient(@Qualifier(SocialConfig.RUNNING_SERVICE_REST_CLIENT) RestClient restClient,
                            RunningServiceClientProperties properties,
                            @Value("${app.internal-token:}") String internalToken) {
        this.restClient = restClient;
        this.properties = properties;
        this.internalToken = internalToken;
    }

    public RouteSnapshot getShareSummary(String runId, String requesterId) {
        if (!properties.isEnabled()) {
            throw new AppException(SocialErrorCode.ROUTE_SHARING_UNAVAILABLE);
        }
        RunShareSummary summary;
        try {
            ApiResponse<RunShareSummary> response = restClient.get()
                    .uri(uri -> uri.path(ApiConstants.INTERNAL_BASE + "/runs/{runId}/share-summary")
                            .queryParam("requesterId", requesterId)
                            .build(runId))
                    .header(ApiConstants.HEADER_INTERNAL_TOKEN, internalToken)
                    .retrieve()
                    .body(SUMMARY_TYPE);
            summary = response == null ? null : response.getResult();
        } catch (HttpClientErrorException.NotFound | HttpClientErrorException.Forbidden e) {
            throw new AppException(SocialErrorCode.RUN_NOT_FOUND);
        } catch (Exception e) {
            log.warn("Running Service unavailable for run {}: {}", runId, e.getMessage());
            throw new AppException(SocialErrorCode.ROUTE_SHARING_UNAVAILABLE);
        }
        // Kiểm tra lại phía mình: không tin hoàn toàn vào service khác khi chia sẻ dữ liệu vị trí
        if (summary == null || !requesterId.equals(summary.getOwnerId())) {
            throw new AppException(SocialErrorCode.RUN_NOT_FOUND);
        }
        String polyline = summary.getPolyline();
        if (polyline != null && polyline.length() > RouteSnapshot.MAX_POLYLINE_LENGTH) {
            polyline = polyline.substring(0, RouteSnapshot.MAX_POLYLINE_LENGTH);
        }
        return RouteSnapshot.builder()
                .runId(summary.getRunId())
                .distanceMeters(summary.getDistanceMeters())
                .durationSeconds(summary.getDurationSeconds())
                .averagePaceSecondsPerKm(summary.getAveragePaceSecondsPerKm())
                .startedAt(summary.getStartedAt())
                .polyline(polyline)
                .build();
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class RunShareSummary {
        private String runId;
        private String ownerId;
        private long distanceMeters;
        private long durationSeconds;
        private Integer averagePaceSecondsPerKm;
        private LocalDateTime startedAt;
        private String polyline;
    }
}
