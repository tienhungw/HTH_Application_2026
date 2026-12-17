package DoAn2026.ClubService.Dto.Request;

import DoAn2026.ClubService.Enums.ClubEventType;
import DoAn2026.ClubService.Validator.ValidClubEvent;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Tạo và sửa sự kiện (sửa là ghi đè toàn bộ). Kiểm tra chéo các trường bằng @ValidClubEvent;
 * phần cần thời điểm hiện tại và cấu hình (giới hạn thời lượng, quãng đường) kiểm tra ở service.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ValidClubEvent
public class ClubEventRequest {

    @Schema(example = "Thử thách 100 km tháng 11")
    @NotBlank(message = "{validation.not_blank}")
    @Size(min = 5, max = 150, message = "{validation.size}")
    private String name;

    @NotBlank(message = "{validation.not_blank}")
    @Size(min = 10, max = 2000, message = "{validation.size}")
    private String description;

    @Schema(description = "DISTANCE_CHALLENGE: chạy nhiều km nhất; FASTEST_TIME: chạy targetDistanceMeters nhanh nhất")
    @NotNull(message = "{validation.not_null}")
    private ClubEventType type;

    @Schema(description = "Bắt buộc với FASTEST_TIME (1000-100000 m), phải để trống với DISTANCE_CHALLENGE", example = "5000")
    private Integer targetDistanceMeters;

    @Schema(description = "Phải ở tương lai, tối đa 180 ngày tới (UTC)", example = "2026-11-10T00:00:00Z")
    @NotNull(message = "{validation.not_null}")
    private LocalDateTime startAt;

    @Schema(description = "Sự kiện dài từ 1 giờ đến 90 ngày", example = "2026-11-30T16:59:59Z")
    @NotNull(message = "{validation.not_null}")
    private LocalDateTime endAt;

    @Schema(description = "Giới hạn số người tham gia (tùy chọn)", example = "100")
    @Min(value = 2, message = "{validation.min}")
    @Max(value = 1000, message = "{validation.max}")
    private Integer maxParticipants;

    @Schema(description = "Ảnh bìa trong thư mục doan2026/clubs/{clubId}/events; đi cặp với coverUrl")
    @Size(max = 255, message = "{validation.size.max}")
    private String coverPublicId;

    @Size(max = 500, message = "{validation.size.max}")
    private String coverUrl;

    public void setName(String name) {
        this.name = name == null ? null : name.trim();
    }

    public void setDescription(String description) {
        this.description = description == null ? null : description.trim();
    }
}
