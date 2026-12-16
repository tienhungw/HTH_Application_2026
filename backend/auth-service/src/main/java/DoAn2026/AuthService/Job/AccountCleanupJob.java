package DoAn2026.AuthService.Job;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.AuthService.Entity.Account;
import DoAn2026.AuthService.Event.AuthEventPublisher;
import DoAn2026.AuthService.Repository.AccountRepository;
import DoAn2026.Common.Enums.AccountStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Xóa hẳn tài khoản đăng ký nhưng không xác thực email sau một thời gian, để email/sdt
 * không bị giữ chỗ mãi (người khác hoặc chính chủ có thể đăng ký lại).
 */
@Slf4j
@Component
public class AccountCleanupJob {

    private final AccountRepository accountRepository;
    private final AuthEventPublisher eventPublisher;
    private final TransactionTemplate transactionTemplate;
    private final Duration unverifiedTtl;

    public AccountCleanupJob(AccountRepository accountRepository,
                             AuthEventPublisher eventPublisher,
                             PlatformTransactionManager transactionManager,
                             @Value("${app.cleanup.unverified-account-ttl:PT24H}") Duration unverifiedTtl) {
        this.accountRepository = accountRepository;
        this.eventPublisher = eventPublisher;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.unverifiedTtl = unverifiedTtl;
    }

    @Scheduled(cron = "0 0 * * * *", zone = "Asia/Ho_Chi_Minh")
    public void purgeUnverifiedAccounts() {
        LocalDateTime before = TimeUtils.now().minus(unverifiedTtl);
        List<Account> candidates = accountRepository.findTop200ByStatusAndCreatedAtBefore(
                AccountStatus.PENDING_VERIFICATION, before);
        int deleted = 0;
        for (Account candidate : candidates) {
            try {
                // Mỗi tài khoản một transaction: một bản ghi lỗi không làm hỏng cả lượt dọn
                Boolean done = transactionTemplate.execute(status -> purge(candidate));
                if (Boolean.TRUE.equals(done)) {
                    deleted++;
                }
            } catch (Exception e) {
                log.error("Failed to purge unverified account {}", candidate.getId(), e);
            }
        }
        if (deleted > 0) {
            log.info("Purged {} unverified accounts created before {}", deleted, before);
        }
    }

    private boolean purge(Account candidate) {
        // Đọc lại trong transaction: người dùng có thể vừa xác thực xong
        return accountRepository.findById(candidate.getId())
                .filter(a -> a.getStatus() == AccountStatus.PENDING_VERIFICATION)
                .map(account -> {
                    accountRepository.delete(account);
                    // User Service dọn hồ sơ trống đã tạo từ event auth.user-registered
                    eventPublisher.publishUserDeleted(account.getId());
                    return true;
                })
                .orElse(false);
    }
}
