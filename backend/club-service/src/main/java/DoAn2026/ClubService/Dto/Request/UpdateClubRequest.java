package DoAn2026.ClubService.Dto.Request;

import DoAn2026.ClubService.Enums.ClubVisibility;
import DoAn2026.ClubService.Validator.AvatarChangePair;
import DoAn2026.Common.Utils.TextUtils;
import DoAn2026.Common.Validator.MediaPair;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * PATCH: trường null = không đổi. Gửi avatarPublicId và avatarUrl cùng là chuỗi rỗng = xóa avatar.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@MediaPair(idField = "avatarPublicId", urlField = "avatarUrl", message = "{club.validation.avatar_pair}")
@AvatarChangePair
public class UpdateClubRequest implements AvatarChangePair.AvatarFields {

    // \S: không nhận chuỗi chỉ có khoảng trắng (null vẫn hợp lệ = không đổi)
    @Size(min = 3, max = 100, message = "{validation.size}")
    @Pattern(regexp = ".*\\S.*", message = "{validation.not_blank}")
    private String name;

    @Size(min = 10, max = 1000, message = "{validation.size}")
    @Pattern(regexp = "(?s).*\\S.*", message = "{validation.not_blank}")
    private String description;

    private ClubVisibility visibility;

    @Schema(description = "Ảnh trong thư mục doan2026/clubs/{clubId}; chuỗi rỗng (cùng avatarUrl) = xóa avatar")
    @Size(max = 255, message = "{validation.size.max}")
    private String avatarPublicId;

    @Size(max = 500, message = "{validation.size.max}")
    private String avatarUrl;

    public void setName(String name) {
        this.name = TextUtils.normalizeName(name);
    }

    public void setDescription(String description) {
        this.description = description == null ? null : description.trim();
    }

    // Không đặt tên isEmpty: Swagger sẽ hiểu nhầm là một trường "empty" của request
    public boolean hasNoChanges() {
        return name == null && description == null && visibility == null && avatarPublicId == null && avatarUrl == null;
    }
}
