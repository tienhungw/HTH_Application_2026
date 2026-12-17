package DoAn2026.SocialService.Dto.Request;

import DoAn2026.Common.Validator.ValidId;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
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
@Schema(description = "Gửi lời mời kết bạn")
public class SendFriendRequestRequest {

    @Schema(format = "uuid", description = "Người muốn kết bạn")
    @NotNull(message = "{validation.not_null}")
    @ValidId
    private String targetUserId;
}
