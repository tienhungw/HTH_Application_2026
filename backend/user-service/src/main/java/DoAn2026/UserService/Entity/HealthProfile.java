package DoAn2026.UserService.Entity;

import DoAn2026.UserService.Enums.Gender;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

/**
 * Thông tin sức khỏe (dữ liệu nhạy cảm): chỉ chủ tài khoản xem được; service nội bộ chỉ nhận
 * các trường cần cho tính toán (chiều cao, cân nặng, mã bệnh lý).
 */
@Entity
@Table(name = "health_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HealthProfile {

    @Id
    @Column(name = "user_id", length = 36)
    private String userId;

    // Dùng chung khóa chính với user_profiles
    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "user_id")
    private UserProfile userProfile;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender", nullable = false, length = 10)
    private Gender gender;

    @Column(name = "height_cm", nullable = false, precision = 4, scale = 1)
    private BigDecimal heightCm;

    @Column(name = "weight_kg", nullable = false, precision = 4, scale = 1)
    private BigDecimal weightKg;

    @Column(name = "has_medical_condition", nullable = false)
    private boolean hasMedicalCondition;

    @Column(name = "other_condition_note", length = 255)
    private String otherConditionNote;

    // Ngưỡng cảnh báo nhịp tim tự đặt (bpm, 100–220); null = Running tự tính theo tuổi / bệnh tim
    @Column(name = "hr_alert_threshold")
    private Short hrAlertThreshold;

    @OneToMany(mappedBy = "healthProfile", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private Set<UserMedicalCondition> conditions = new HashSet<>();

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
