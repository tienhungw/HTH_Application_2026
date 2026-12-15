package DoAn2026.Common.Event.Payload;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Payload của các event do User Service phát.
 * Đây là hợp đồng giữa các service (kể cả service Python): không tự ý đổi tên trường.
 */
public final class UserPayloads {
    private UserPayloads() {}

    // user.profile-completed
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProfileCompletedPayload {
        private String userId;
        private LocalDateTime completedAt;
    }

    // user.profile-updated
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProfileUpdatedPayload {
        private String userId;
        private String displayName;
        private String avatarUrl;
        private LocalDateTime updatedAt;
    }
}
