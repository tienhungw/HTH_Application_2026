package DoAn2026.RunningService.Dto.Response;

import DoAn2026.RunningService.Enums.LocationSource;


import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "SOS đã gửi (Social nhắn SMS cho liên hệ khẩn cấp, báo cho bạn bè)")
public class SosResponse {

    @Schema(format = "uuid", description = "Dùng để báo đã an toàn: POST /api/v1/sos/alerts/{sosId}/resolve (Social)")
    private String sosId;

    @Schema(description = "Bấm lại trong 60 giây: trả SOS cũ, không gửi lần nữa")
    private boolean duplicate;

    private LocationSource locationSource;

    private Double latitude;

    private Double longitude;

    @Schema(description = "Link Google Maps, null nếu không có vị trí")
    private String mapsUrl;
}
