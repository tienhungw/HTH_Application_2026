package DoAn2026.SocialService.Repository;

import DoAn2026.SocialService.Entity.Article;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ArticleRepository extends JpaRepository<Article, Long>, JpaSpecificationExecutor<Article> {

    // Bài nổi bật cho trang chủ theo thứ tự admin sắp; cùng thứ tự thì bài mới đăng trước. Pageable giới hạn số bài
    @Query("SELECT a FROM Article a WHERE a.featured = TRUE "
            + "AND a.status = DoAn2026.SocialService.Enums.ArticleStatus.PUBLISHED "
            + "ORDER BY a.featuredOrder ASC, a.publishedAt DESC, a.id")
    List<Article> findFeatured(Pageable pageable);
}
