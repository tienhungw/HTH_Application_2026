package DoAn2026.UserService.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Objects;

/**
 * Bệnh lý người dùng chọn. Khóa chính là id số tự tăng; cặp (user_id, condition_id) là UNIQUE (V4, trước là khóa ghép).
 * equals/hashCode theo cặp (người dùng, bệnh lý) chứ không theo id: id chỉ có sau khi insert, còn Set trong
 * HealthProfile cần nhận ra cùng một bệnh khi cập nhật (giữ dòng cũ thay vì xóa rồi chèn lại cùng cặp).
 */
@Entity
@Table(name = "user_medical_conditions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserMedicalCondition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private HealthProfile healthProfile;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "condition_id", nullable = false, updatable = false)
    private MedicalCondition condition;

    @Column(name = "note", length = 255)
    private String note;

    public String userId() {
        return healthProfile == null ? null : healthProfile.getUserId();
    }

    public Long conditionId() {
        return condition == null ? null : condition.getId();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof UserMedicalCondition other)) {
            return false;
        }
        return userId() != null && conditionId() != null
                && Objects.equals(userId(), other.userId()) && Objects.equals(conditionId(), other.conditionId());
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId(), conditionId());
    }
}
