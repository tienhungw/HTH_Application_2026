package DoAn2026.UserService.Dto.Response;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Liên hệ khẩn cấp")
public class EmergencyContactResponse {

    private Long id;
    private String contactName;
    private String phoneNumber;
    private String relationship;

    // Lombok sinh isDefault() cho boolean, Jackson sẽ đặt tên "default" nếu không khai báo rõ
    @JsonProperty("isDefault")
    private boolean isDefault;

    private LocalDateTime createdAt;
}
