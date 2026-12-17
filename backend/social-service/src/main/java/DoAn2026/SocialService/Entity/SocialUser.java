package DoAn2026.SocialService.Entity;

import DoAn2026.Common.Entity.AuditableEntity;
import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.Common.Enums.UserRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.domain.Persistable;


/**
 * Bản sao người dùng (tên, avatar, trạng thái) cập nhật từ event của Auth và User, để hiển thị danh sách
 * bạn bè, tin nhắn... bằng một truy vấn IN thay vì gọi User Service cho từng người. Không sửa bằng API.
 * Id gán tay (userId) nên implements Persistable để save() không phải SELECT trước khi INSERT.
 */
@Entity
@Table(name = "social_users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SocialUser extends AuditableEntity implements Persistable<String> {

    @Id
    @Column(name = "user_id", length = 36)
    private String userId;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 10)
    private UserRole role;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_status", nullable = false, length = 25)
    private AccountStatus accountStatus;

    @Transient
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Builder.Default
    private boolean isNew = true;

    @Override
    public String getId() {
        return userId;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.isNew = false;
    }

    // Chỉ người ACTIVE mới nhận lời mời, tin nhắn mới và xuất hiện trong tìm kiếm
    public boolean isActive() {
        return accountStatus == AccountStatus.ACTIVE;
    }

    public boolean isDeleted() {
        return accountStatus == AccountStatus.DELETED;
    }
}
