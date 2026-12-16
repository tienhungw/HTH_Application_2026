package DoAn2026.AuthService.Event;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.AuthService.Entity.Account;
import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.Common.Event.EventPublisher;
import DoAn2026.Common.Event.Payload.AuthPayloads.AccountStatusChangedPayload;
import DoAn2026.Common.Event.Payload.AuthPayloads.ContactChangedPayload;
import DoAn2026.Common.Event.Payload.AuthPayloads.SessionReplacedPayload;
import DoAn2026.Common.Event.Payload.AuthPayloads.UserDeletedPayload;
import DoAn2026.Common.Event.Payload.AuthPayloads.UserRegisteredPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Dựng payload và phát event của Auth. Luôn dùng publishAfterCommit để event chỉ đi ra
 * khi dữ liệu đã thực sự lưu; key là accountId để giữ thứ tự event của từng người dùng.
 */
@Component
@RequiredArgsConstructor
public class AuthEventPublisher {

    private final EventPublisher eventPublisher;

    public void publishUserRegistered(Account account, String displayName) {
        eventPublisher.publishAfterCommit(KafkaTopics.AUTH_USER_REGISTERED, key(account.getId()),
                UserRegisteredPayload.builder()
                        .userId(account.getId())
                        .email(account.getEmail())
                        .phoneNumber(account.getPhoneNumber())
                        .displayName(displayName)
                        .role(account.getRole())
                        .status(account.getStatus())
                        .registeredAt(TimeUtils.now())
                        .build());
    }

    public void publishAccountStatusChanged(Account account, AccountStatus fromStatus, String reason) {
        eventPublisher.publishAfterCommit(KafkaTopics.AUTH_ACCOUNT_STATUS_CHANGED, key(account.getId()),
                AccountStatusChangedPayload.builder()
                        .userId(account.getId())
                        .fromStatus(fromStatus)
                        .toStatus(account.getStatus())
                        .reason(reason)
                        .changedAt(TimeUtils.now())
                        .build());
    }

    // Gửi cả email và sdt hiện tại để User Service chỉ cần ghi đè, không phải đoán trường nào đổi
    public void publishContactChanged(Account account) {
        eventPublisher.publishAfterCommit(KafkaTopics.AUTH_CONTACT_CHANGED, key(account.getId()),
                ContactChangedPayload.builder()
                        .userId(account.getId())
                        .email(account.getEmail())
                        .phoneNumber(account.getPhoneNumber())
                        .changedAt(TimeUtils.now())
                        .build());
    }

    public void publishUserDeleted(String accountId) {
        eventPublisher.publishAfterCommit(KafkaTopics.AUTH_USER_DELETED, key(accountId),
                UserDeletedPayload.builder()
                        .userId(accountId)
                        .deletedAt(TimeUtils.now())
                        .build());
    }

    // Key = accountId: các lần đổi phiên của một tài khoản nằm cùng partition, giữ thứ tự
    public void publishSessionReplaced(String accountId, String newSid, String previousSid, LocalDateTime replacedAt) {
        eventPublisher.publishAfterCommit(KafkaTopics.AUTH_SESSION_REPLACED, key(accountId),
                SessionReplacedPayload.builder()
                        .accountId(accountId)
                        .newSid(newSid)
                        .previousSid(previousSid)
                        .replacedAt(replacedAt)
                        .build());
    }

    private static String key(String accountId) {
        return accountId.toString();
    }
}
