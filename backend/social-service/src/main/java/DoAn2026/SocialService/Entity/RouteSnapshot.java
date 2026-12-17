package DoAn2026.SocialService.Entity;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Bản chụp tuyến đường lúc chia sẻ (lưu JSONB trong messages.route_snapshot), không phải entity.
 * Chụp lại thay vì tham chiếu để tin nhắn vẫn hiển thị được khi buổi chạy bị sửa hoặc xóa bên Running.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RouteSnapshot {

    public static final int MAX_POLYLINE_LENGTH = 5000;

    @Schema(format = "uuid")
    private String runId;
    private long distanceMeters;
    private long durationSeconds;
    private Integer averagePaceSecondsPerKm;
    private LocalDateTime startedAt;
    // Encoded polyline (thuật toán của Google), tối đa 5000 ký tự
    private String polyline;
    // Chỉ có ở tin INVITE: lời mời chạy tương ứng và giờ hẹn
    private Long invitationId;
    private LocalDateTime scheduledAt;
}
