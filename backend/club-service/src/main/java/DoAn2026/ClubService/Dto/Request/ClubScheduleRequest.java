package DoAn2026.ClubService.Dto.Request;

import DoAn2026.ClubService.Validator.CoordinatePair;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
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
@CoordinatePair
public class ClubScheduleRequest implements CoordinatePair.CoordinateFields {

    @Schema(example = "Chạy sáng hồ Tây")
    @NotBlank(message = "{validation.not_blank}")
    @Size(min = 3, max = 100, message = "{validation.size}")
    private String title;

    @Schema(description = "1 = Thứ Hai ... 7 = Chủ Nhật", example = "6")
    @NotNull(message = "{validation.not_null}")
    @Min(value = 1, message = "{validation.min}")
    @Max(value = 7, message = "{validation.max}")
    private Integer dayOfWeek;

    @Schema(description = "Giờ bắt đầu theo giờ Việt Nam, dạng HH:mm", example = "05:30")
    @NotNull(message = "{validation.not_null}")
    @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "{validation.pattern}")
    private String startTime;

    @NotNull(message = "{validation.not_null}")
    @Min(value = 15, message = "{validation.min}")
    @Max(value = 300, message = "{validation.max}")
    private Integer durationMinutes;

    @Schema(example = "Cổng Nhà hát lớn")
    @NotBlank(message = "{validation.not_blank}")
    @Size(min = 3, max = 200, message = "{validation.size}")
    private String locationName;

    @Schema(description = "Đi cặp với longitude", example = "21.0285")
    @DecimalMin(value = "-90", message = "{validation.decimal.min}")
    @DecimalMax(value = "90", message = "{validation.decimal.max}")
    private Double latitude;

    @Schema(example = "105.8542")
    @DecimalMin(value = "-180", message = "{validation.decimal.min}")
    @DecimalMax(value = "180", message = "{validation.decimal.max}")
    private Double longitude;

    @Size(max = 500, message = "{validation.size.max}")
    private String note;

    @Schema(defaultValue = "true")
    private Boolean active;

    public void setTitle(String title) {
        this.title = title == null ? null : title.trim();
    }

    public void setLocationName(String locationName) {
        this.locationName = locationName == null ? null : locationName.trim();
    }
}
