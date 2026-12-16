package DoAn2026.UserService.Entity;

import DoAn2026.Common.Entity.AuditableEntity;
import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.UserService.Enums.Language;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;
import org.springframework.data.domain.Persistable;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Hồ sơ người dùng. userId lấy từ Auth (không tự sinh); email, sdt, trạng thái là bản sao chỉ đọc
 * được cập nhật qua event của Auth.
 * DynamicUpdate: chỉ ghi cột thay đổi, để thao tác sửa hồ sơ không ghi đè bộ đếm quãng đường
 * vừa được câu UPDATE tăng trực tiếp (event run.completed) cập nhật song song.
 */
@Entity
@Table(name = "user_profiles")
@DynamicUpdate
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserProfile extends AuditableEntity implements Persistable<String> {

    @Id
    @Column(name = "user_id", length = 36)
    private String userId;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(name = "email", nullable = false, length = 255)
    private String email;

    // Null với tài khoản tạo bằng Google/Facebook cho tới khi người dùng thêm số (PUT /api/v1/auth/phone)
    @Column(name = "phone_number", length = 15)
    private String phoneNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_status", nullable = false, length = 25)
    private AccountStatus accountStatus;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Column(name = "avatar_public_id", length = 255)
    private String avatarPublicId;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "bio", length = 500)
    private String bio;

    @Convert(converter = Language.DbConverter.class)
    @Column(name = "language", nullable = false, length = 5)
    private Language language;

    @Column(name = "onboarding_completed_at")
    private LocalDateTime onboardingCompletedAt;

    @Column(name = "total_distance_m", nullable = false)
    private long totalDistanceM;

    @Column(name = "total_runs", nullable = false)
    private int totalRuns;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @OneToOne(mappedBy = "userProfile", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    private HealthProfile healthProfile;

    @OneToMany(mappedBy = "userProfile", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("isDefault DESC, createdAt ASC")
    @Builder.Default
    private List<EmergencyContact> emergencyContacts = new ArrayList<>();

    // Id gán tay nên Spring Data không tự biết bản ghi mới hay cũ; cờ này giúp save() gọi persist
    // luôn mà không SELECT trước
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

    public boolean isOnboardingCompleted() {
        return onboardingCompletedAt != null;
    }

    // Chỉ tài khoản đang hoạt động mới hiện cho người khác xem (khóa/chờ xác thực/đã xóa đều ẩn)
    public boolean isPubliclyVisible() {
        return accountStatus == AccountStatus.ACTIVE;
    }

    public void addRun(long distanceMeters) {
        this.totalDistanceM += Math.max(0, distanceMeters);
        this.totalRuns += 1;
    }
}
