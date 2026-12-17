package DoAn2026.SocialService.Service;

import DoAn2026.SocialService.Dto.Request.RegisterPushTokenRequest;
import DoAn2026.SocialService.Dto.Request.UnregisterPushTokenRequest;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * Push tới điện thoại: gửi (bất đồng bộ) và quản lý token push của người dùng. Gộp lớp PushService cũ và PushTokenService.
 */
public interface PushService {

    /**
     * Gửi push tới mọi thiết bị của người nhận. Chạy bất đồng bộ trên pushExecutor và luôn được gọi sau commit:
     * lỗi gửi chỉ được log, không làm hỏng thao tác của người dùng. Token Expo báo không còn hợp lệ thì bị xóa.
     */
    void sendToUsers(Collection<String> userIds, String title, String body, Map<String, String> data);


    // Token đã thuộc người khác thì gán lại: điện thoại đổi người đăng nhập
    void register(RegisterPushTokenRequest request);

    // Token không có hoặc của người khác vẫn coi là thành công: không làm hỏng luồng đăng xuất
    void unregister(UnregisterPushTokenRequest request);

    // Tài khoản đăng nhập ở nơi khác: xóa token có last_used_at trước thời điểm đổi phiên
    int removeTokensBefore(String userId, LocalDateTime before);
}
