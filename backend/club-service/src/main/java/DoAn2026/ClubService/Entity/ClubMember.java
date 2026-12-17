package DoAn2026.ClubService.Entity;

import DoAn2026.ClubService.Enums.ClubRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Một người trong một CLB (UNIQUE club_id, user_id). Rời hoặc bị xóa thì xóa hẳn dòng để vào lại được.
 */
@Entity
@Table(name = "club_members")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClubMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "club_id", nullable = false, updatable = false, length = 36)
    private String clubId;

    @Column(name = "user_id", nullable = false, updatable = false, length = 36)
    private String userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 15)
    private ClubRole role;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private LocalDateTime joinedAt;

    @Column(name = "role_changed_at", nullable = false)
    private LocalDateTime roleChangedAt;

    public boolean isLeader() {
        return role == ClubRole.LEADER;
    }

    public void changeRole(ClubRole to, LocalDateTime now) {
        this.role = to;
        this.roleChangedAt = now;
    }
}
