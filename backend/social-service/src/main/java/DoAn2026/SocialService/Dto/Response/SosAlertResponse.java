package DoAn2026.SocialService.Dto.Response;

import DoAn2026.SocialService.Enums.SosAlertStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Một lần gửi SOS và kết quả gửi tới liên hệ khẩn cấp, bạn bè")
public class SosAlertResponse {

    @Schema(format = "uuid")
    private String id;
    @Schema(format = "uuid")
    private String runId;
    private Double latitude;
    private Double longitude;
    @Schema(description = "Link Google Maps; null nếu không có vị trí")
    private String mapUrl;

    private String note;
    private SosAlertStatus status;
    private LocalDateTime triggeredAt;
    private LocalDateTime resolvedAt;
    private List<SosDeliveryResponse> deliveries;
}
