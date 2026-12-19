package DoAn2026.RunningService.Entity;

import DoAn2026.Common.Entity.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.ArrayList;
import java.util.List;

/**
 * Đánh giá của người chạy cho một buổi chạy (một buổi một đánh giá, sửa được trong 24 giờ).
 */
@Entity
@Table(name = "run_ratings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RunRating extends AuditableEntity {

    @Id
    @Column(name = "run_id", length = 36)
    private String runId;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @Column(name = "rating", nullable = false)
    private short rating;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "tags", nullable = false, columnDefinition = "varchar(20)[]")
    private List<String> tags = new ArrayList<>();

    @Column(name = "comment", length = 500)
    private String comment;
}
