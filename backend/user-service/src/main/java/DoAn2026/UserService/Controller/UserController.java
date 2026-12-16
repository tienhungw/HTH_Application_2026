package DoAn2026.UserService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Validator.ValidId;
import DoAn2026.UserService.Dto.Response.MedicalConditionResponse;
import DoAn2026.UserService.Dto.Response.PublicProfileResponse;
import DoAn2026.UserService.Service.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Đường dẫn cụ thể (/users/me, /users/medical-conditions) luôn được Spring ưu tiên hơn /users/{userId};
 * khai báo userId kiểu ID nên "me" hay chuỗi sai định dạng không bao giờ lọt vào đây (trả lỗi 1001).
 * Gộp PublicUserController và MedicalConditionController (mỗi lớp một endpoint); đường dẫn giữ nguyên.
 */
@RestController
@RequestMapping(ApiConstants.API_BASE + "/users")
@RequiredArgsConstructor
@Tag(name = "Người dùng", description = "Hồ sơ công khai của người khác và danh mục dùng cho màn hình hồ sơ")
public class UserController {

    private final ProfileService profileService;
    private final MessageTranslator translator;

    @GetMapping("/medical-conditions")
    @Operation(summary = "Danh mục bệnh lý",
            description = "Dữ liệu cho màn hình nhập thông tin sức khỏe. Tên theo Accept-Language. \"Không có bệnh\" không "
                    + "nằm trong danh mục mà là hasMedicalCondition=false; bệnh khác ghi vào otherConditionNote.")
    public ApiResponse<List<MedicalConditionResponse>> medicalConditions() {
        return ApiResponse.success(profileService.getActiveConditions(), translator.get("user.medical_conditions.success"));
    }

    @GetMapping("/{userId}")
    @Operation(summary = "Xem hồ sơ công khai",
            description = "Chỉ có tên, ảnh, tiểu sử, ngày tham gia, thành tích chạy. Không có email, số điện thoại, "
                    + "ngày sinh, sức khỏe, liên hệ khẩn cấp. Tài khoản không hoạt động thì trả 3014.")
    public ApiResponse<PublicProfileResponse> getPublicProfile(@PathVariable @ValidId String userId) {
        return ApiResponse.success(profileService.getPublicProfile(userId), translator.get("user.public_profile.success"));
    }
}
