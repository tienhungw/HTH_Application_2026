package DoAn2026.ClubService.Repository;

import DoAn2026.ClubService.Entity.ClubPost;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ClubPostRepository extends JpaRepository<ClubPost, Long> {

    // Bài ghim trước, rồi mới nhất (dùng index ix_posts_club)
    Page<ClubPost> findByClubIdOrderByPinnedDescCreatedAtDescIdAsc(String clubId, Pageable pageable);

    Optional<ClubPost> findByIdAndClubId(Long id, String clubId);

    long countByClubIdAndPinnedTrue(String clubId);
}
