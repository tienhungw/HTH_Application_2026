package DoAn2026.ClubService.Dto.Request;

import DoAn2026.ClubService.Enums.ClubVisibility;
import DoAn2026.ClubService.Validator.AvatarChangePair;
import DoAn2026.Common.Utils.TextUtils;
import DoAn2026.Common.Validator.MediaPair;
import DoAn2026.Common.Validator.ValidId;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * Tên và mô tả được chuẩn hóa ngay khi đọc JSON để @Size kiểm tra đúng độ dài thật
 * (ràng buộc database tính trên btrim).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@MediaPair(idField = "avatarPublicId", urlField = "avatarUrl", message = "{club.validation.avatar_pair}")
@AvatarChangePair
public class CreateClubRequestRequest implements AvatarChangePair.AvatarFields {

    @Schema(example = "Hà Nội Runners")
    @NotBlank(message = "{validation.not_blank}")
    @Size(min = 3, max = 100, message = "{validation.size}")
    private String name;

    @NotBlank(message = "{validation.not_blank}")
    @Size(min = 10, max = 1000, message = "{validation.size}")
    private String description;

    @NotNull(message = "{validation.not_null}")
    private ClubVisibility visibility;

    @Schema(description = "Upload trước bằng /clubs/requests/avatar/signature; đi cặp với avatarUrl")
    @Size(max = 255, message = "{validation.size.max}")
    private String avatarPublicId;

    @Size(max = 500, message = "{validation.size.max}")
    private String avatarUrl;
    @Schema(description = "Bạn bè mời làm cộng tác viên (tối đa 5). CLB được duyệt thì mỗi người nhận lời mời vai trò "
            + "COLLABORATOR; chấp nhận mới vào CLB.")
    @Size(max = 5, message = "{validation.size.max}")
    private List<@ValidId String> collaboratorIds;

    public void setName(String name) {
        this.name = TextUtils.normalizeName(name);
    }

    public void setDescription(String description) {
        this.description = description == null ? null : description.trim();
    }
}
