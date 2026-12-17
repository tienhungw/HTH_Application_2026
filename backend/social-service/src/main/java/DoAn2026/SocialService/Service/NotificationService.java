package DoAn2026.SocialService.Service;

import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.SocialService.Dto.Response.MarkAllReadResponse;
import DoAn2026.SocialService.Dto.Response.NotificationResponse;
import DoAn2026.SocialService.Dto.Response.UnreadNotificationCountResponse;
import DoAn2026.SocialService.Entity.Notification;
import DoAn2026.SocialService.Enums.NotificationType;

import java.util.Collection;
import java.util.Locale;
import java.util.Map;

public interface NotificationService {

    /**
     * Tạo thông báo cho nhiều người trong transaction hiện tại. Bỏ người không ACTIVE và chính actor.
     * sourceEventId khác null thì mỗi người chỉ nhận một lần cho một event (Kafka giao lại không tạo trùng).
     * Sau commit mới đẩy STOMP và gửi push.
     *
     * @return số thông báo thực sự được tạo
     */
    int notify(Collection<String> recipientIds, NotificationType type, String actorId, String referenceType,
               String referenceId, Map<String, String> params, String sourceEventId);

    // Tiêu đề và nội dung dịch theo locale lúc trả ra, không lưu câu đã dịch
    NotificationResponse toResponse(Notification notification, Map<String, UserSummaryResponse> actors, Locale locale);

    String renderTitle(NotificationType type, Map<String, String> params, Locale locale);

    String renderBody(NotificationType type, Map<String, String> params, Locale locale);

    // ---------- Hộp thông báo của người dùng hiện tại (icon chuông) ----------


    PageResponse<NotificationResponse> getNotifications(boolean unreadOnly, int page, int size);

    UnreadNotificationCountResponse getUnreadCount();

    NotificationResponse markRead(Long notificationId);

    MarkAllReadResponse markAllRead();

    void delete(Long notificationId);
}
