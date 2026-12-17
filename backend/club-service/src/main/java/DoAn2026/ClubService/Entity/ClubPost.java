package DoAn2026.ClubService.Entity;

import DoAn2026.Common.Entity.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


/**
 * Bài đăng ở mục "Hoạt động" của CLB, do Collaborator trở lên viết.
 */
@Entity
@Table(name = "club_posts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClubPost extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "club_id", nullable = false, updatable = false, length = 36)
    private String clubId;

    @Column(name = "author_id", nullable = false, updatable = false, length = 36)
    private String authorId;

    @Column(name = "title", nullable = false, length = 150)
    private String title;

    @Column(name = "content", nullable = false, length = 5000)
    private String content;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Column(name = "image_public_id", length = 255)
    private String imagePublicId;

    @Column(name = "pinned", nullable = false)
    private boolean pinned;

    // Hai người quản lý cùng sửa một bài: người lưu sau bị từ chối thay vì ghi đè
    @Version
    @Column(name = "version", nullable = false)
    private Long version;
}
