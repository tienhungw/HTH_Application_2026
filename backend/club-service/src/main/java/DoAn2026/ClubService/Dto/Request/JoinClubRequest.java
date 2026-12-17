package DoAn2026.ClubService.Dto.Request;

import io.swagger.v3.oas.annotations.media.Schema;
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
public class JoinClubRequest {

    @Schema(description = "Lời nhắn gửi kèm yêu cầu tham gia CLB riêng tư (tùy chọn)")
    @Size(max = 300, message = "{validation.size.max}")
    private String message;
}
