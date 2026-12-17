package DoAn2026.ClubService.Dto.Response;

import DoAn2026.ClubService.Enums.ClubStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
@Schema(description = "Sự kiện kèm trạng thái câu lạc bộ (trang quản trị)")
public class AdminClubEventResponse extends ClubEventResponse {

    private ClubStatus clubStatus;
}
