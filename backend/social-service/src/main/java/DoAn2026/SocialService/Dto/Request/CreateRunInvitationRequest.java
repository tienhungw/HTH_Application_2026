package DoAn2026.SocialService.Dto.Request;

import DoAn2026.Common.Validator.ValidId;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
@Schema(description = "Mời bạn bè chạy cùng")
public class CreateRunInvitationRequest {

    @Schema(format = "uuid", description = "Bạn bè được mời")
    @NotNull(message = "{validation.not_null}")
    @ValidId
    private String inviteeId;

    @Schema(description = "Lời nhắn (tùy chọn)", example = "Sáng mai 6h chạy Hồ Gươm nhé")
    @Size(max = 200, message = "{validation.size.max}")
    private String message;

    @Schema(description = "Thời gian hẹn (tùy chọn): sau hiện tại ít nhất 5 phút, không quá 7 ngày")
    private LocalDateTime scheduledAt;
    @Schema(description = "Tuyến đã chọn từ gợi ý tuyến (tùy chọn): id tuyến của Route Service")
    @Size(max = 36, message = "{validation.size.max}")
    private String routeId;
    @Schema(description = "Cự ly tuyến (m), đi cùng routePolyline")
    @Min(value = 100, message = "{validation.min}")
    @Max(value = 100000, message = "{validation.max}")
    private Integer routeDistanceMeters;
    @Schema(description = "Đường đi của tuyến, Google encoded polyline")
    @Size(max = 20000, message = "{validation.size.max}")
    private String routePolyline;
}
