package DoAn2026.ClubService.Dto.Response;

import DoAn2026.Common.Dto.UserSummaryResponse;
import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "Bài đăng ở mục Hoạt động của câu lạc bộ")
public class ClubPostResponse {
    private Long id;
    @Schema(format = "uuid")
    private String clubId;
    private UserSummaryResponse author;
    private String title;
    private String content;
    private String imageUrl;
    private boolean pinned;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @Schema(description = "Người đang xem sửa/xóa được bài này (Collaborator trở lên)")
    private boolean editable;
}
