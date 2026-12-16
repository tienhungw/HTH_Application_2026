package DoAn2026.UserService.Dto.Response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Chỉ thông tin công khai: không có email, sdt, ngày sinh, sức khỏe, liên hệ khẩn cấp.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Hồ sơ công khai của người dùng khác")
public class PublicProfileResponse {

    @Schema(format = "uuid")
    private String userId;
    private String displayName;
    private String avatarUrl;
    private String bio;
    private LocalDateTime joinedAt;
    private BigDecimal totalDistanceKm;
    private int totalRuns;
}
