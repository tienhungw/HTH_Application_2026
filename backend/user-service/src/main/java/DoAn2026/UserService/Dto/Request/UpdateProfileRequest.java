package DoAn2026.UserService.Dto.Request;

import DoAn2026.Common.Validator.ValidDateOfBirth;
import DoAn2026.UserService.Enums.Language;
import DoAn2026.UserService.Validator.TrimmedLength;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * PATCH: trường null nghĩa là không đổi.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Cập nhật thông tin cá nhân; trường bỏ trống (null) được giữ nguyên")
public class UpdateProfileRequest {

    @Schema(description = "Tên hiển thị, 2-100 ký tự sau khi bỏ khoảng trắng hai đầu", example = "Nguyễn Văn Chạy")
    @TrimmedLength(min = 2, max = 100, message = "{validation.size}")
    private String displayName;

    @Schema(description = "Ngày sinh", example = "2000-05-20")
    @ValidDateOfBirth(minAge = 10, maxAge = 100)
    private LocalDate dateOfBirth;

    @Schema(description = "Giới thiệu bản thân; gửi chuỗi rỗng \"\" để xóa", example = "Chạy 5km mỗi sáng")
    @Size(max = 500, message = "{validation.size.max}")
    private String bio;

    @Schema(description = "Ngôn ngữ giao diện: vi hoặc en (trước đây là PATCH /users/me/settings)", example = "en")
    private Language language;
}
