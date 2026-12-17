package DoAn2026.ClubService.Client;

import DoAn2026.ClubService.Configuration.ClubConfig;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.ClubService.Service.ClubService;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Exception.AppException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;

/**
 * Gọi API nội bộ của Social Service (quan hệ bạn bè nằm bên Social). Không bao giờ gọi trong transaction:
 * Social chậm không được giữ khóa dòng của Club.
 */
@Slf4j
@Service
public class SocialClient {

    private static final ParameterizedTypeReference<ApiResponse<FriendshipCheck>> CHECK_TYPE =
            new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<ApiResponse<List<String>>> IDS_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient restClient;
    private final String internalToken;

    public SocialClient(@Qualifier(ClubConfig.SOCIAL_SERVICE_REST_CLIENT) RestClient restClient,
                        @Value("${app.internal-token:}") String internalToken) {
        this.restClient = restClient;
        this.internalToken = internalToken;
    }

    /**
     * Mời bạn là thao tác người dùng đang chờ: Social lỗi thì báo lỗi rõ ràng thay vì cho mời người lạ.
     *
     * @throws AppException SOCIAL_SERVICE_UNAVAILABLE khi lỗi mạng/5xx
     */
    public boolean areFriends(String a, String b) {
        try {
            ApiResponse<FriendshipCheck> response = restClient.get()
                    .uri(uri -> uri.path(ApiConstants.INTERNAL_BASE + "/social/friendships/check")
                            .queryParam("userA", a)
                            .queryParam("userB", b)
                            .build())
                    .header(ApiConstants.HEADER_INTERNAL_TOKEN, internalToken)
                    .retrieve()
                    .body(CHECK_TYPE);
            return response != null && response.getResult() != null && response.getResult().isFriends();
        } catch (RestClientException e) {
            log.warn("Cannot check friendship {} - {}: {}", a, b, e.getMessage());
            throw new AppException(ClubErrorCode.SOCIAL_SERVICE_UNAVAILABLE);
        }
    }

    // Dùng cho gợi ý CLB (phần 6C): thiếu gợi ý không làm hỏng màn hình nên lỗi chỉ log WARN
    public List<String> friendIds(String userId) {
        try {
            ApiResponse<List<String>> response = restClient.get()
                    .uri(ApiConstants.INTERNAL_BASE + "/social/users/{userId}/friend-ids", userId)
                    .header(ApiConstants.HEADER_INTERNAL_TOKEN, internalToken)
                    .retrieve()
                    .body(IDS_TYPE);
            return response == null || response.getResult() == null ? List.of() : response.getResult();
        } catch (RestClientException e) {
            log.warn("Cannot load friend ids of {}: {}", userId, e.getMessage());
            return List.of();
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class FriendshipCheck {
        private boolean friends;
    }
}
