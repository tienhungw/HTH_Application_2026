package DoAn2026.AuthService.Repository;

import DoAn2026.AuthService.Entity.LoginHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LoginHistoryRepository extends JpaRepository<LoginHistory, Long> {

    List<LoginHistory> findTop20ByAccountIdOrderByLoggedInAtDesc(String accountId);
}
