package DoAn2026.AuthService.Service;

import DoAn2026.AuthService.Entity.Account;
import DoAn2026.AuthService.Entity.AccountStatusLog;
import DoAn2026.AuthService.Repository.AccountStatusLogRepository;
import DoAn2026.Common.Enums.AccountStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;


/**
 * Chuyển trạng thái tài khoản theo máy trạng thái và ghi account_status_logs.
 * MANDATORY: phải chạy chung transaction với thay đổi của người gọi.
 */
@Service
@RequiredArgsConstructor
public class AccountStatusService {

    private final AccountStatusLogRepository logRepository;

    // MANDATORY: đổi trạng thái và ghi log phải nằm chung transaction với thay đổi của người gọi
    @Transactional(propagation = Propagation.MANDATORY)
    public AccountStatus changeStatus(Account account, AccountStatus to, String reason, String performedBy) {
        AccountStatus from = account.changeStatus(to);
        logRepository.save(AccountStatusLog.builder()
                .account(account)
                .fromStatus(from)
                .toStatus(to)
                .reason(reason)
                .performedBy(performedBy)
                .build());
        return from;
    }
}
