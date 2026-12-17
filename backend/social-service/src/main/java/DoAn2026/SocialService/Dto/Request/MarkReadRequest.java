package DoAn2026.SocialService.Dto.Request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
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
public class MarkReadRequest {

    @Schema(description = "seq của tin mới nhất đã hiển thị trên màn hình; lớn hơn last_seq thì được kẹp lại", example = "12")
    @NotNull(message = "{validation.not_null}")
    @Min(value = 1, message = "{validation.min}")
    private Long seq;
}
