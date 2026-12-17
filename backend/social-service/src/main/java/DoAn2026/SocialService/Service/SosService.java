package DoAn2026.SocialService.Service;

import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.SocialService.Dto.Response.SosAlertResponse;


/**
 * SOS: gửi SMS tới liên hệ khẩn cấp và thông báo cho bạn bè khi Running Service phát sos.triggered.
 */
public interface SosService {

    // Gọi từ listener Kafka; event giao lại không gửi SMS lần hai
    void handleTriggered(EventEnvelope<Object> envelope);

    PageResponse<SosAlertResponse> getMyAlerts(int page, int size);

    // "Tôi đã an toàn": báo lại cho những ai đã nhận SOS
    SosAlertResponse resolve(String alertId);
}
