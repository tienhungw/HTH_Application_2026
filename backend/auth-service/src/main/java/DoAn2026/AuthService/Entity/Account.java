package DoAn2026.AuthService.Entity;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.AuthService.Enums.SocialProvider;
import DoAn2026.AuthService.Exception.AuthErrorCode;
import DoAn2026.Common.Entity.AuditableEntity;
import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.Common.Enums.UserRole;
import DoAn2026.Common.Exception.AppException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.hibernate.annotations.UuidGenerator;

/**
 * Tài khoản đăng nhập. Chỉ chứa thông tin xác thực; hồ sơ (tên, avatar...) thuộc User Service.
 * Unique email/sdt là unique có điều kiện (deleted_at IS NULL) nên khai báo trong Flyway, không khai báo ở đây.
 */
@Entity
@Table(name = "accounts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Account extends AuditableEntity {

    // Các chuyển trạng thái hợp lệ (mục 7 của đặc tả)
    private static final Map<AccountStatus, Set<AccountStatus>> ALLOWED_TRANSITIONS = Map.of(
            AccountStatus.PENDING_VERIFICATION, EnumSet.of(AccountStatus.ACTIVE),
            AccountStatus.ACTIVE, EnumSet.of(AccountStatus.LOCKED, AccountStatus.DELETED),
            AccountStatus.LOCKED, EnumSet.of(AccountStatus.ACTIVE, AccountStatus.DELETED),
            AccountStatus.DELETED, EnumSet.noneOf(AccountStatus.class));

    @Id
    @UuidGenerator
    @Column(length = 36)
    private String id;

    @Column(name = "email", nullable = false, length = 255)
    private String email;

    // Null với tài khoản tạo từ Google/Facebook cho tới khi người dùng thêm (PUT /auth/phone)
    @Column(name = "phone_number", length = 15)
    private String phoneNumber;

    // Null với tài khoản tạo từ Google/Facebook cho tới khi người dùng đặt mật khẩu (PUT /auth/password)
    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 10)
    private UserRole role;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 25)
    private AccountStatus status;

    @Column(name = "email_verified_at")
    private LocalDateTime emailVerifiedAt;

    @Column(name = "profile_completed", nullable = false)
    private boolean profileCompleted;

    @Column(name = "failed_login_count", nullable = false)
    private short failedLoginCount;

    @Column(name = "login_locked_until")
    private LocalDateTime loginLockedUntil;

    @Column(name = "password_changed_at")
    private LocalDateTime passwordChangedAt;

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    // Liên kết Google/Facebook; chỉ đọc qua Account (thêm/xóa bằng AccountIdentityRepository)
    @OneToMany(mappedBy = "account", fetch = FetchType.LAZY)
    @Builder.Default
    private List<AccountIdentity> identities = new ArrayList<>();

    public boolean hasPassword() {
        return passwordHash != null;
    }

    public List<SocialProvider> linkedProviders() {
        return identities.stream().map(AccountIdentity::getProvider).sorted().toList();
    }

    public boolean isActive() {
        return status == AccountStatus.ACTIVE;
    }

    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    // Khóa tạm do đăng nhập sai nhiều lần (khác với LOCKED do admin khóa)
    public boolean isLoginTemporarilyLocked(LocalDateTime now) {
        return loginLockedUntil != null && loginLockedUntil.isAfter(now);
    }

    /**
     * Chuyển trạng thái theo máy trạng thái; chuyển sang DELETED thì đặt luôn deletedAt
     * để giữ ràng buộc ck_accounts_deleted_consistency.
     *
     * @return trạng thái trước khi chuyển (để ghi log và phát event)
     */
    public AccountStatus changeStatus(AccountStatus to) {
        AccountStatus from = this.status;
        if (!ALLOWED_TRANSITIONS.getOrDefault(from, Set.of()).contains(to)) {
            throw new AppException(AuthErrorCode.INVALID_STATUS_TRANSITION);
        }
        this.status = to;
        if (to == AccountStatus.DELETED) {
            this.deletedAt = TimeUtils.now();
        }
        return from;
    }

    public void resetLoginFailures() {
        this.failedLoginCount = 0;
        this.loginLockedUntil = null;
    }
}
