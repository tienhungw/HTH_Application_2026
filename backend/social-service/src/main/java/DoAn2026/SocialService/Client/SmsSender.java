package DoAn2026.SocialService.Client;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Nhà cung cấp SMS cho SOS, chọn theo app.sms.provider: LOG (chỉ ghi log), ESMS hoặc ANDROID_GATEWAY.
 */
public interface SmsSender {

    // Không ném exception khi nhà cung cấp từ chối: trả success = false để ghi sos_deliveries
    SmsResult send(String phoneNumber, String content);

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    class SmsResult {
        private boolean success;
        private String providerMessageId;
        private String errorMessage;
    }
}
