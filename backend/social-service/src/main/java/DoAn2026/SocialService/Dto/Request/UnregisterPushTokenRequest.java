package DoAn2026.SocialService.Dto.Request;

import jakarta.validation.constraints.NotBlank;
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
public class UnregisterPushTokenRequest {

    @NotBlank(message = "{validation.not_blank}")
    @Size(max = 255, message = "{validation.size.max}")
    private String token;
}
