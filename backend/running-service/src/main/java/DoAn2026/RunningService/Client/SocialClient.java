package DoAn2026.RunningService.Client;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.RunningService.Configuration.RunningConfig;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Social Service: hai người có là bạn bè không (GET /internal/social/friendships/check). Lỗi gọi thì coi như không phải
 * bạn bè (đóng an toàn: không lộ buổi chạy khi không kiểm tra được).
 */
@Slf4j
@Component
public class SocialClient {

    private static final ParameterizedTypeReference<ApiResponse<FriendshipCheck>> TYPE = new ParameterizedTypeReference<>() {};

    private final RestClient restClient;
    private final String internalToken;

    public SocialClient(@Qualifier(RunningConfig.SOCIAL_SERVICE_REST_CLIENT) RestClient restClient,
                        @Value("${app.internal-token:}") String internalToken) {
        this.restClient = restClient;
        this.internalToken = internalToken;
    }

    public boolean areFriends(String a, String b) {
        try {
            ApiResponse<FriendshipCheck> response = restClient.get()
                    .uri(uri -> uri.path(ApiConstants.INTERNAL_BASE + "/social/friendships/check")
                            .queryParam("userA", a)
                            .queryParam("userB", b)
                            .build())
                    .header(ApiConstants.HEADER_INTERNAL_TOKEN, internalToken)
                    .retrieve()
                    .body(TYPE);
            return response != null && response.getResult() != null && response.getResult().isFriends();
        } catch (Exception e) {
            log.warn("Cannot check friendship {} - {}: {}", a, b, e.getMessage());
            return false;
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    public static class FriendshipCheck {
        private boolean friends;
    }
}
