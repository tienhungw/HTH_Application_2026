package DoAn2026.ClubService.Dto.Request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Xóa CLB không hoàn tác được: bắt nhập lại tên để chống bấm nhầm.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeleteClubRequest {

    @Schema(description = "Nhập lại đúng tên CLB (không phân biệt hoa thường) để xác nhận")
    @NotBlank(message = "{validation.not_blank}")
    private String confirmName;
}
