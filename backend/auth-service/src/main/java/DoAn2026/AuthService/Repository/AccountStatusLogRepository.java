package DoAn2026.AuthService.Repository;

import DoAn2026.AuthService.Entity.AccountStatusLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;


public interface AccountStatusLogRepository extends JpaRepository<AccountStatusLog, Long> {

    Page<AccountStatusLog> findByAccountIdOrderByCreatedAtDesc(String accountId, Pageable pageable);
}
