package DoAn2026.ClubService.Repository;

import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Enums.ClubStatus;
import DoAn2026.Common.Utils.Ids;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ClubRepository extends JpaRepository<Club, String>, JpaSpecificationExecutor<Club> {

    /**
     * CLB0001, CLB0002... lpad cắt bớt chuỗi dài hơn 4 ký tự, nên từ 10000 trở đi dùng nguyên số
     * (CLB10000), khớp ràng buộc ck_clubs_code cho phép 4–7 chữ số.
     */
    @Query(value = "SELECT 'CLB' || CASE WHEN s.v < 10000 THEN lpad(s.v::text, 4, '0') ELSE s.v::text END "
            + "FROM (SELECT nextval('club_code_seq') AS v) s", nativeQuery = true)
    String nextClubCode();

    // Cùng biểu thức với ux_clubs_alive_name; excludeId để đổi tên chính mình (đổi hoa thường) không bị coi là trùng
    @Query(value = "SELECT EXISTS (SELECT 1 FROM clubs WHERE status <> 'DELETED' AND lower(btrim(name)) = :nameKey "
            + "AND id <> :excludeId)", nativeQuery = true)
    boolean existsAliveWithName(@Param("nameKey") String nameKey, @Param("excludeId") String excludeId);

    // Tạo CLB mới: không có id nào cần loại trừ (không truyền null: "id <> NULL" luôn cho kết quả NULL)
    default boolean existsAliveWithName(String nameKey) {
        return existsAliveWithName(nameKey, Ids.NIL);
    }

    /**
     * Thêm thành viên: cộng 1 chỉ khi còn chỗ, trong một câu lệnh nên hai người vào cùng lúc không vượt giới hạn.
     *
     * @return 1 nếu cộng được, 0 nếu CLB đã đủ người
     */
    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE clubs SET member_count = member_count + 1 WHERE id = :id AND member_count < :max",
            nativeQuery = true)
    int incrementMemberCount(@Param("id") String id, @Param("max") int max);

    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE clubs SET member_count = member_count - :count WHERE id = :id AND member_count >= :count",
            nativeQuery = true)
    int decrementMemberCount(@Param("id") String id, @Param("count") int count);

    // Đăng sự kiện +1, hủy sự kiện đã đăng -1; không bao giờ xuống dưới 0 (ck_clubs_counts)
    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE clubs SET published_event_count = GREATEST(published_event_count + :delta, 0) WHERE id = :id",
            nativeQuery = true)
    int addPublishedEventCount(@Param("id") String id, @Param("delta") int delta);

    // Thống kê admin: 5 CLB đang hoạt động đông thành viên nhất / nhiều sự kiện nhất
    List<Club> findTop5ByStatusOrderByMemberCountDescIdAsc(ClubStatus status);

    List<Club> findTop5ByStatusOrderByPublishedEventCountDescIdAsc(ClubStatus status);
}
