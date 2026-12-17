package DoAn2026.SocialService.Client;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.Map;

/**
 * Nhà cung cấp push notification, chọn theo app.push.provider: LOG (dev) hoặc EXPO.
 */
public interface PushSender {

    /**
     * @return các token nhà cung cấp báo không còn hợp lệ (app đã gỡ), người gọi xóa khỏi database
     */
    List<String> send(List<PushMessage> messages);

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    class PushMessage {
        private String token;
        private String title;
        private String body;
        // type, referenceType, referenceId: để app mở đúng màn hình khi người dùng bấm vào
        private Map<String, String> data;
    }
}
