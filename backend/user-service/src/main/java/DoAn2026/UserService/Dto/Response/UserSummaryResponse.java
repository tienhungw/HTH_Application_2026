package DoAn2026.UserService.Dto.Response;

import DoAn2026.Common.Enums.AccountStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


/**
 * Thông tin rút gọn để service khác hiển thị tên/avatar (bạn bè, câu lạc bộ, bảng xếp hạng).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserSummaryResponse {

    @Schema(format = "uuid")
    private String userId;
    private String displayName;
    private String avatarUrl;
    private AccountStatus accountStatus;
}
