package DoAn2026.AuthService.Configuration;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.AuthService.Configuration.AuthProperties.AdminProperties;
import DoAn2026.AuthService.Entity.Account;
import DoAn2026.AuthService.Event.AuthEventPublisher;
import DoAn2026.AuthService.Repository.AccountRepository;
import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.Common.Enums.UserRole;
import DoAn2026.Common.Utils.ContactUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;

/**
 * Tạo tài khoản quản trị đầu tiên khi hệ thống chưa có admin nào, vì không có API nào
 * cấp quyền ADMIN (đăng ký luôn là USER).
 */
@Slf4j
@Configuration
public class ApplicationInitConfig {

    private static final String ADMIN_DISPLAY_NAME = "Administrator";

    @Bean
    public ApplicationRunner adminInitializer(AdminProperties adminProperties,
                                              AccountRepository accountRepository,
                                              PasswordEncoder passwordEncoder,
                                              AuthEventPublisher eventPublisher,
                                              PlatformTransactionManager transactionManager) {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        return args -> tx.executeWithoutResult(status -> {
            if (accountRepository.existsByRole(UserRole.ADMIN)) {
                return;
            }
            if (!adminProperties.isConfigured()) {
                log.warn("No ADMIN account exists and ADMIN_EMAIL / ADMIN_PHONE / ADMIN_PASSWORD are not set: skipping admin creation");
                return;
            }

            String email = ContactUtils.normalizeEmail(adminProperties.getEmail());
            String phone = ContactUtils.normalizePhone(adminProperties.getPhone());
            if (!ContactUtils.isValidPhone(phone)) {
                log.warn("ADMIN_PHONE '{}' is not a valid Vietnamese phone number: skipping admin creation", adminProperties.getPhone());
                return;
            }
            if (accountRepository.existsByEmailAndDeletedAtIsNull(email)
                    || accountRepository.existsByPhoneNumberAndDeletedAtIsNull(phone)) {
                log.warn("ADMIN_EMAIL or ADMIN_PHONE is already used by another account: skipping admin creation");
                return;
            }

            LocalDateTime now = TimeUtils.now();
            Account admin = accountRepository.save(Account.builder()
                    .email(email)
                    .phoneNumber(phone)
                    .passwordHash(passwordEncoder.encode(adminProperties.getPassword()))
                    .role(UserRole.ADMIN)
                    .status(AccountStatus.ACTIVE)
                    .emailVerifiedAt(now)
                    .profileCompleted(true)
                    .failedLoginCount((short) 0)
                    .build());
            eventPublisher.publishUserRegistered(admin, ADMIN_DISPLAY_NAME);
            log.info("Created default ADMIN account {}", admin.getId());
        });
    }
}
