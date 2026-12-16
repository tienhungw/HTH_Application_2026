package DoAn2026.AuthService.Repository;

import DoAn2026.AuthService.Entity.Account;
import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.Common.Enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, String> {

    Optional<Account> findByEmailAndDeletedAtIsNull(String email);

    Optional<Account> findByPhoneNumberAndDeletedAtIsNull(String phone);

    boolean existsByEmailAndDeletedAtIsNull(String email);

    boolean existsByPhoneNumberAndDeletedAtIsNull(String phone);

    boolean existsByRole(UserRole role);

    // Dùng cho job dọn tài khoản chưa xác thực, giới hạn 200 bản ghi mỗi lần chạy
    List<Account> findTop200ByStatusAndCreatedAtBefore(AccountStatus status, LocalDateTime before);
}
