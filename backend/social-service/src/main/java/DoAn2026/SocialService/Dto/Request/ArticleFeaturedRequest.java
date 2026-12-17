package DoAn2026.SocialService.Dto.Request;

import DoAn2026.SocialService.Validator.FeaturedOrderRequired;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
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
@FeaturedOrderRequired
public class ArticleFeaturedRequest {

    @NotNull(message = "{validation.not_null}")
    private Boolean featured;

    @Schema(description = "Thứ tự trên trang chủ, 1 lên đầu. Bắt buộc khi featured = true, bỏ qua khi false", example = "1")
    @Min(value = 1, message = "{validation.min}")
    @Max(value = 100, message = "{validation.max}")
    private Integer featuredOrder;
}
