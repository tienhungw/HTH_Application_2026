package DoAn2026.ClubService.Dto.Request;

import DoAn2026.ClubService.Enums.UploadPurpose;
import DoAn2026.Common.Validator.ValidId;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


/**
 * Xin chữ ký upload ảnh (thay 4 API: /clubs/requests/avatar/signature, /clubs/{clubId}/avatar/signature,
 * /clubs/{clubId}/events/cover/signature, /clubs/{clubId}/posts/image/signature). clubId bắt buộc trừ CLUB_REQUEST_AVATAR.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Xin chữ ký upload ảnh lên Cloudinary")
public class UploadSignatureRequest {

    @Schema(description = "CLUB_REQUEST_AVATAR, CLUB_AVATAR, EVENT_COVER hoặc POST_IMAGE", example = "POST_IMAGE")
    @NotNull(message = "{validation.not_null}")
    private UploadPurpose purpose;

    @Schema(format = "uuid", description = "CLB của ảnh; bắt buộc trừ CLUB_REQUEST_AVATAR")
    @ValidId
    private String clubId;
}
