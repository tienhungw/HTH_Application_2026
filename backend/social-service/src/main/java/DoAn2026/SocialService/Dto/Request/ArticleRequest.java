package DoAn2026.SocialService.Dto.Request;

import DoAn2026.Common.Validator.MediaPair;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Tạo và sửa bài báo (sửa là ghi đè toàn bộ). Tiêu đề và tóm tắt được trim ngay khi đọc JSON
 * để @Size kiểm tra đúng độ dài thật (ràng buộc ck_articles_title tính trên btrim).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@MediaPair(idField = "coverPublicId", urlField = "coverUrl", message = "{social.validation.article.cover_pair}")
public class ArticleRequest {

    @Schema(example = "5 bài khởi động trước khi chạy")
    @NotBlank(message = "{validation.not_blank}")
    @Size(min = 5, max = 200, message = "{validation.size}")
    private String title;

    @NotBlank(message = "{validation.not_blank}")
    @Size(min = 10, max = 500, message = "{validation.size}")
    private String summary;

    @Schema(description = "Markdown, lưu nguyên văn")
    @NotBlank(message = "{validation.not_blank}")
    @Size(max = 50000, message = "{validation.size.max}")
    private String content;

    @Schema(description = "Đi cặp với coverUrl; ảnh phải nằm trong thư mục doan2026/articles/", example = "doan2026/articles/2026-10/abc")
    @Size(max = 255, message = "{validation.size.max}")
    private String coverPublicId;

    @Size(max = 500, message = "{validation.size.max}")
    private String coverUrl;

    @Size(max = 500, message = "{validation.size.max}")
    @Pattern(regexp = "^https?://.+", message = "{validation.url.invalid}")
    private String sourceUrl;

    public void setTitle(String title) {
        this.title = title == null ? null : title.trim();
    }

    public void setSummary(String summary) {
        this.summary = summary == null ? null : summary.trim();
    }
}
