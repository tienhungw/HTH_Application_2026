package DoAn2026.ClubService.Dto.Request;

import DoAn2026.Common.Validator.MediaPair;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Tạo và sửa bài đăng (sửa là ghi đè toàn bộ, bỏ qua notifyMembers).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@MediaPair(idField = "imagePublicId", urlField = "imageUrl", message = "{club.validation.image_pair}")
public class ClubPostRequest {

    @Schema(example = "Lịch chạy tuần này")
    @NotBlank(message = "{validation.not_blank}")
    @Size(min = 3, max = 150, message = "{validation.size}")
    private String title;

    @NotBlank(message = "{validation.not_blank}")
    @Size(max = 5000, message = "{validation.size.max}")
    private String content;

    @Schema(description = "Ảnh trong thư mục doan2026/clubs/{clubId}/posts; đi cặp với imageUrl")
    @Size(max = 255, message = "{validation.size.max}")
    private String imagePublicId;

    @Size(max = 500, message = "{validation.size.max}")
    private String imageUrl;

    @Schema(description = "Ghim lên đầu (tối đa 3 bài)", defaultValue = "false")
    private Boolean pinned;

    @Schema(description = "Gửi thông báo cho mọi thành viên; chỉ dùng khi tạo", defaultValue = "false")
    private Boolean notifyMembers;

    public void setTitle(String title) {
        this.title = title == null ? null : title.trim();
    }

    public void setContent(String content) {
        this.content = content == null ? null : content.trim();
    }
}
