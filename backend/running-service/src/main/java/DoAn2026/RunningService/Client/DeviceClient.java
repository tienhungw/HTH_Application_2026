package DoAn2026.RunningService.Client;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Enums.DeviceConnectionStatus;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.RunningService.Configuration.RunningConfig;
import DoAn2026.RunningService.Exception.RunningErrorCode;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class DeviceClient {

    private static final ParameterizedTypeReference<ApiResponse<UserDevice>> TYPE = new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<ApiResponse<List<DeviceAnomaly>>> ANOMALIES =
            new ParameterizedTypeReference<>() {};

    // Mã lỗi của Device Service (dải 6xxx) khi giữ thiết bị
    static final int DEVICE_IN_USE = 6016;
    static final int DEVICE_NOT_PAIRED = 6014;
    static final int DEVICE_DISABLED = 6007;

    private final RestClient restClient;
    private final String internalToken;
    private final ObjectMapper objectMapper;

    public DeviceClient(@Qualifier(RunningConfig.DEVICE_SERVICE_REST_CLIENT) RestClient restClient,
                        @Value("${app.internal-token:}") String internalToken,
                        ObjectMapper objectMapper) {
        this.restClient = restClient;
        this.internalToken = internalToken;
        this.objectMapper = objectMapper;
    }

    public UserDevice findUserDevice(String userId) {
        try {
            ApiResponse<UserDevice> response = restClient.get()
                    .uri(ApiConstants.INTERNAL_BASE + "/devices/users/{userId}", userId)
                    .header(ApiConstants.HEADER_INTERNAL_TOKEN, internalToken)
                    .retrieve()
                    .body(TYPE);
            if (response == null || response.getResult() == null) {
                throw new IllegalStateException("empty response");
            }
            return response.getResult();
        } catch (Exception e) {
            log.warn("Device Service unavailable for user {}: {}", userId, e.getMessage());
            throw unavailable("running.dependency.device");
        }
    }

    /**
     * Giữ thiết bị cho buổi chạy (phiên sử dụng): từ lúc này bản tin cảm biến thuộc về userId.
     *
     * @throws AppException 7014 nếu tài khoản khác đang giữ thiết bị, 7005 nếu không còn ghép, 7009 nếu Device Service lỗi
     */
    public void acquireSession(String deviceId, String userId, String runId) {
        try {
            restClient.post()
                    .uri(ApiConstants.INTERNAL_BASE + "/devices/{deviceId}/sessions", deviceId)
                    .header(ApiConstants.HEADER_INTERNAL_TOKEN, internalToken)
                    .body(Map.of("userId", userId, "runId", runId))
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException e) {
            int code = errorCode(e);
            if (code == DEVICE_IN_USE) {
                throw new AppException(RunningErrorCode.DEVICE_IN_USE_BY_ANOTHER_ACCOUNT);
            }
            if (code == DEVICE_NOT_PAIRED || code == DEVICE_DISABLED) {
                throw new AppException(RunningErrorCode.DEVICE_NOT_PAIRED);
            }
            log.warn("Device Service rejected session of device {} for run {}: {}", deviceId, runId, e.getMessage());
            throw unavailable("running.dependency.device");
        } catch (Exception e) {
            log.warn("Device Service unavailable while reserving device {}: {}", deviceId, e.getMessage());
            throw unavailable("running.dependency.device");
        }
    }

    /**
     * Trả thiết bị sau khi buổi chạy kết thúc. Device Service bỏ qua nếu thiết bị không còn giữ cho runId.
     *
     * @throws RuntimeException khi gọi lỗi (DeviceSessionReleaser thử lại)
     */
    public void releaseSession(String deviceId, String runId) {
        restClient.delete()
                .uri(ApiConstants.INTERNAL_BASE + "/devices/{deviceId}/sessions/{runId}", deviceId, runId)
                .header(ApiConstants.HEADER_INTERNAL_TOKEN, internalToken)
                .retrieve()
                .toBodilessEntity();
    }

    /**
     * Lịch sử IMPOSSIBLE_TRAVEL của thiết bị trong khoảng thời gian (trang admin). Lỗi thì trả rỗng: chỉ là thông tin thêm.
     */
    public List<DeviceAnomaly> findAnomalies(String deviceId, LocalDateTime from, LocalDateTime to) {
        try {
            ApiResponse<List<DeviceAnomaly>> response = restClient.get()
                    .uri(uri -> uri.path(ApiConstants.INTERNAL_BASE + "/devices/{deviceId}/anomalies")
                            .queryParam("from", from)
                            .queryParam("to", to)
                            .build(deviceId))
                    .header(ApiConstants.HEADER_INTERNAL_TOKEN, internalToken)
                    .retrieve()
                    .body(ANOMALIES);
            return response == null || response.getResult() == null ? List.of() : response.getResult();
        } catch (Exception e) {
            log.warn("Cannot load anomalies of device {}: {}", deviceId, e.getMessage());
            return List.of();
        }
    }

    private int errorCode(HttpClientErrorException e) {
        try {
            JsonNode body = objectMapper.readTree(e.getResponseBodyAsString());
            return body.path("code").asInt(-1);
        } catch (Exception ignored) {
            return -1;
        }
    }

    static AppException unavailable(String serviceKey) {
        return new AppException(RunningErrorCode.DEPENDENCY_UNAVAILABLE, new DefaultMessageSourceResolvable(serviceKey));
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class UserDevice {
        private boolean paired;
        private String deviceId;
        private String deviceCode;
        private DeviceConnectionStatus connectionStatus;
        // Thiết bị dùng chung đang được tài khoản khác giữ cho một buổi chạy
        private boolean inUseByAnotherAccount;
    }

    // Một lần IMPOSSIBLE_TRAVEL trong lịch sử thiết bị
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class DeviceAnomaly {
        private LocalDateTime detectedAt;
        private String userId;
        private String detail;
    }
}
