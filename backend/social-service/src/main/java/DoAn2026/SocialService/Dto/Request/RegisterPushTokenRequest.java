package DoAn2026.SocialService.Dto.Request;

import DoAn2026.SocialService.Enums.PushPlatform;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
public class RegisterPushTokenRequest {

    @Schema(description = "Expo push token của máy (khi provider = EXPO phải đúng định dạng ExponentPushToken[...])",
            example = "ExponentPushToken[xxxxxxxxxxxxxxxxxxxxxx]")
    @NotBlank(message = "{validation.not_blank}")
    @Size(max = 255, message = "{validation.size.max}")
    private String token;

    @NotNull(message = "{validation.not_null}")
    private PushPlatform platform;

    @Schema(description = "Tên máy để người dùng nhận ra thiết bị", example = "iPhone 13")
    @Size(max = 100, message = "{validation.size.max}")
    private String deviceName;
}
