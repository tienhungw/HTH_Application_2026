package DoAn2026.ClubService.Dto.Request;

import DoAn2026.Common.Validator.ValidId;
import io.swagger.v3.oas.annotations.media.Schema;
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
public class TransferLeadershipRequest {

    @NotNull(message = "{validation.not_null}")
    @Schema(format = "uuid")
    @ValidId
    private String newLeaderId;
}
