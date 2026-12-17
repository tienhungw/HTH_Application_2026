package DoAn2026.DeviceService.Dto.Response;

import DoAn2026.DeviceService.Enums.DeviceHistoryEventType;
import DoAn2026.DeviceService.Enums.DeviceHistoryReason;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
/**
 * Dùng cho cả lịch sử của người dùng (GET /devices/me/history) và của admin (GET /admin/devices/{id}/history).
 * userId, performedBy chỉ mapper của admin điền (DeviceMapper.toAdminHistory); với người dùng luôn null và không xuất
 * hiện trong JSON, để người dùng không thấy tài khoản khác đã ghép thiết bị hay admin nào thao tác.
 */
@Schema(description = "Một lần ghép nối, gỡ, vô hiệu hoặc chuyển trạng thái kết nối")
public class DeviceHistoryResponse {

    private Long id;
    @Schema(format = "uuid")
    private String deviceId;
    private String deviceCode;
    private DeviceHistoryEventType eventType;
    private DeviceHistoryReason reason;
    private String note;
    private LocalDateTime createdAt;

    @Schema(format = "uuid", description = "Chỉ có ở API admin: tài khoản liên quan tại thời điểm xảy ra")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String userId;

    @Schema(format = "uuid", description = "Chỉ có ở API admin: người thao tác; không có trường này nghĩa là hệ thống tự ghi")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String performedBy;
}
