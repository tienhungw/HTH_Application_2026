package DoAn2026.ClubService.Dto.Request;

import DoAn2026.ClubService.Enums.ClubRole;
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
public class ChangeRoleRequest {

    @Schema(description = "COLLABORATOR hoặc MEMBER; chuyển Leader dùng /transfer-leadership", example = "COLLABORATOR")
    @NotNull(message = "{validation.not_null}")
    private ClubRole role;
}
