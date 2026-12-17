package DoAn2026.SocialService.Job;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.SocialService.Configuration.SocialServiceProperties.SocialProperties;
import DoAn2026.SocialService.Repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * Xóa thông báo quá hạn lưu (mặc định 90 ngày) để bảng notifications không phình mãi.
 * Chạy 3 giờ sáng giờ Việt Nam, lúc ít người dùng.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationCleanupJob {

    private final NotificationRepository notificationRepository;
    private final SocialProperties socialProperties;
    private final Clock clock;

    @Scheduled(cron = "0 0 3 * * *", zone = "Asia/Ho_Chi_Minh")
    @Transactional
    public void deleteExpired() {
        // Thời hạn giữ thông báo (Period/Duration) tính theo giờ Việt Nam
        LocalDateTime before = TimeUtils.now(clock).minus(socialProperties.getNotificationRetention());
        int deleted = notificationRepository.deleteByCreatedAtBefore(before);
        log.info("Deleted {} notification(s) created before {}", deleted, before);
    }
}
