package DoAn2026.SocialService.Entity;

import DoAn2026.Common.Entity.AuditableEntity;
import DoAn2026.SocialService.Enums.ArticleStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

import java.time.LocalDateTime;

/**
 * Bài báo cho trang chủ, admin soạn và đăng.
 */
@Entity
@Table(name = "articles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Article extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "summary", nullable = false, length = 500)
    private String summary;

    @Column(name = "content", nullable = false, columnDefinition = "text")
    private String content;

    @Column(name = "cover_url", length = 500)
    private String coverUrl;

    @Column(name = "cover_public_id", length = 255)
    private String coverPublicId;

    @Column(name = "source_url", length = 500)
    private String sourceUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private ArticleStatus status;

    @Column(name = "featured", nullable = false)
    private boolean featured;

    @Column(name = "featured_order")
    private Short featuredOrder;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "author_id", nullable = false, updatable = false, length = 36)
    private String authorId;

    // Hai admin cùng sửa một bài: người lưu sau bị từ chối thay vì ghi đè
    @Version
    @Column(name = "version", nullable = false)
    private Long version;
}
