package DoAn2026.Common.Dto;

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
/**
 * Thông tin rút gọn của một người dùng trong response của social-service và club-service (bản sao người dùng ở mỗi
 * service). user-service có UserSummaryResponse riêng (thêm accountStatus) cho API nội bộ.
 */
@Schema(description = "Thông tin rút gọn của một người dùng")
public class UserSummaryResponse {

    @Schema(format = "uuid")
    private String userId;
    @Schema(description = "Người đã xóa tài khoản hiển thị \"Người dùng đã xóa tài khoản\"")
    private String displayName;

    private String avatarUrl;
}
