package DoAn2026.UserService.Dto.Request;

import DoAn2026.Common.Validator.ValidId;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Danh sách id cần lấy thông tin rút gọn (tối đa 100)")
public class UserSummariesRequest {

    @NotEmpty(message = "{validation.not_empty}")
    @Size(max = 100, message = "{validation.size.max}")
    @ArraySchema(schema = @Schema(format = "uuid"))
    @JsonDeserialize(contentUsing = ValidId.Deserializer.class)
    private List<@NotNull(message = "{validation.not_null}") @ValidId String> userIds;
}
