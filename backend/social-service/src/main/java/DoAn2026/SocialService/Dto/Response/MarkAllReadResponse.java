package DoAn2026.SocialService.Dto.Response;

import io.swagger.v3.oas.annotations.media.Schema;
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
public class MarkAllReadResponse {

    @Schema(description = "Số thông báo vừa được đánh dấu đã đọc")
    private int updatedCount;
}
