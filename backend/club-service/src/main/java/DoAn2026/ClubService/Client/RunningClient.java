package DoAn2026.ClubService.Client;

import DoAn2026.ClubService.Configuration.ClubConfig;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.ClubService.Service.ClubService;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Exception.AppException;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;


/**
 * Gọi API nội bộ của Running Service. Chỉ dùng sau khi đã kiểm tra quyền Leader/Collaborator trong sự kiện.
 */
@Slf4j
@Component
public class RunningClient {

    private static final ParameterizedTypeReference<ApiResponse<JsonNode>> TYPE = new ParameterizedTypeReference<>() {};

    private final RestClient restClient;
    private final String internalToken;

    public RunningClient(@Qualifier(ClubConfig.RUNNING_SERVICE_REST_CLIENT) RestClient restClient,
                         @Value("${app.internal-token:}") String internalToken) {
        this.restClient = restClient;
        this.internalToken = internalToken;
    }

    /**
     * Tóm tắt buổi chạy để chia sẻ (ShareSummaryResponse của Running: runId, ownerId, distanceMeters, durationSeconds,
     * averagePaceSecondsPerKm, startedAt, polyline). Running chỉ trả khi requesterId là chủ buổi chạy đã kết thúc.
     */
    public JsonNode shareSummary(String runId, String requesterId) {
        try {
            ApiResponse<JsonNode> response = restClient.get()
                    .uri(uri -> uri.path(ApiConstants.INTERNAL_BASE + "/runs/{runId}/share-summary")
                            .queryParam("requesterId", requesterId)
                            .build(runId))
                    .header(ApiConstants.HEADER_INTERNAL_TOKEN, internalToken)
                    .retrieve()
                    .body(TYPE);
            if (response == null || response.getResult() == null) {
                throw new IllegalStateException("empty response");
            }
            return response.getResult();
        } catch (Exception e) {
            log.warn("Cannot load share summary of run {}: {}", runId, e.getMessage());
            throw new AppException(ClubErrorCode.RUN_NOT_SHAREABLE);
        }
    }

    /**
     * Đường chạy (GeoJSON) và các khoảng nghi ngờ của buổi chạy, trả nguyên dạng của Running
     * (RunIntegrityTrackResponse).
     */
    public JsonNode integrityTrack(String runId) {
        try {
            ApiResponse<JsonNode> response = restClient.get()
                    .uri(ApiConstants.INTERNAL_BASE + "/runs/{runId}/integrity", runId)
                    .header(ApiConstants.HEADER_INTERNAL_TOKEN, internalToken)
                    .retrieve()
                    .body(TYPE);
            if (response == null || response.getResult() == null) {
                throw new IllegalStateException("empty response");
            }
            return response.getResult();
        } catch (Exception e) {
            log.warn("Cannot load integrity track of run {}: {}", runId, e.getMessage());
            throw new AppException(ClubErrorCode.RUN_TRACK_UNAVAILABLE);
        }
    }
}
