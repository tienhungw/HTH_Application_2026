package DoAn2026.Common.Event.Payload;

import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.Common.Enums.UserRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Payload của các event do Auth Service phát.
 * Đây là hợp đồng giữa các service (kể cả service Python): không tự ý đổi tên trường.
 */
public final class AuthPayloads {
    private AuthPayloads() {}

    // auth.user-registered
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UserRegisteredPayload {
        private String userId;
        private String email;
        private String phoneNumber;
        private String displayName;
        private UserRole role;
        private AccountStatus status;
        private LocalDateTime registeredAt;
    }

    // auth.account-status-changed
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AccountStatusChangedPayload {
        private String userId;
        private AccountStatus fromStatus;
        private AccountStatus toStatus;
        private String reason;
        private LocalDateTime changedAt;
    }

    // auth.contact-changed
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ContactChangedPayload {
        private String userId;
        private String email;
        private String phoneNumber;
        private LocalDateTime changedAt;
    }

    // auth.session-replaced: phiên mới newSid thay mọi phiên cũ của accountId
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SessionReplacedPayload {
        private String accountId;
        private String newSid;
        // sid hiện hành trước lần đăng nhập này (có thể null nếu chưa ghi nhận)
        private String previousSid;
        private LocalDateTime replacedAt;
    }

    // auth.user-deleted
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UserDeletedPayload {
        private String userId;
        private LocalDateTime deletedAt;
    }
}
