package DoAn2026.SocialService.Dto.Request;

import DoAn2026.SocialService.Enums.ReportType;
import DoAn2026.SocialService.Validator.ValidReportTarget;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * Tiêu đề và nội dung được trim ngay khi đọc JSON để @Size kiểm tra đúng độ dài thật.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ValidReportTarget
public class CreateReportRequest {

    @NotNull(message = "{validation.not_null}")
    private ReportType type;

    @Schema(description = "Bắt buộc (UUID) với REPORT_USER, REPORT_MESSAGE, REPORT_CLUB; tùy chọn với FEEDBACK, COMPLAINT")
    @Size(max = 64, message = "{validation.size.max}")
    private String targetId;

    @Schema(example = "Tin nhắn xúc phạm")
    @NotBlank(message = "{validation.not_blank}")
    @Size(min = 5, max = 150, message = "{validation.size}")
    private String title;

    @NotBlank(message = "{validation.not_blank}")
    @Size(min = 10, max = 2000, message = "{validation.size}")
    private String content;

    @Schema(description = "Link ảnh Cloudinary đã upload bằng chữ ký /reports/attachments/signature (tối đa 3)")
    @Builder.Default
    @Size(max = 3, message = "{validation.size.max}")
    private List<@NotBlank(message = "{validation.not_blank}") @Size(max = 500, message = "{validation.size.max}") String>
            attachments = new ArrayList<>();

    public void setTitle(String title) {
        this.title = title == null ? null : title.trim();
    }

    public void setContent(String content) {
        this.content = content == null ? null : content.trim();
    }

    // JSON gửi "attachments": null thì coi như không có ảnh
    public void setAttachments(List<String> attachments) {
        this.attachments = attachments == null ? new ArrayList<>() : attachments;
    }
}
