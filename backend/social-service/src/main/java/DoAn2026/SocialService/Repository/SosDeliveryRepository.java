package DoAn2026.SocialService.Repository;

import DoAn2026.SocialService.Entity.SosDelivery;
import DoAn2026.SocialService.Enums.SosChannel;
import DoAn2026.SocialService.Enums.SosDeliveryStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface SosDeliveryRepository extends JpaRepository<SosDelivery, Long> {

    List<SosDelivery> findByAlertIdOrderByIdAsc(String alertId);

    // Kết quả gửi của cả một trang cảnh báo trong một truy vấn
    List<SosDelivery> findByAlertIdInOrderByIdAsc(Collection<String> alertIds);

    // Đã gửi được SMS lần đầu thì khi đóng cảnh báo mới gửi tin "đã an toàn"
    boolean existsByAlertIdAndChannelAndStatusAndFollowUpFalse(String alertId, SosChannel channel, SosDeliveryStatus status);
}
