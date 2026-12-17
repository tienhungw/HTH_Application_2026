package DoAn2026.SocialService.Dto.Request;

import DoAn2026.SocialService.Enums.ReportStatus;
import DoAn2026.SocialService.Validator.AdminNoteRequired;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
@AdminNoteRequired
public class UpdateReportStatusRequest {

    @Schema(description = "IN_PROGRESS, RESOLVED hoặc REJECTED (không nhận PENDING)", example = "RESOLVED")
    @NotNull(message = "{validation.not_null}")
    private ReportStatus status;

    @Schema(description = "Bắt buộc khi RESOLVED hoặc REJECTED; người gửi đọc được ghi chú này")
    @Size(max = 1000, message = "{validation.size.max}")
    private String adminNote;

    // Chỉ có khoảng trắng thì coi như không có ghi chú
    public void setAdminNote(String adminNote) {
        String trimmed = adminNote == null ? null : adminNote.trim();
        this.adminNote = trimmed == null || trimmed.isEmpty() ? null : trimmed;
    }
}
