package DoAn2026.UserService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.UserService.Dto.Request.HealthProfileRequest;
import DoAn2026.UserService.Dto.Request.OnboardingRequest;
import DoAn2026.UserService.Dto.Request.UpdateAvatarRequest;
import DoAn2026.UserService.Dto.Request.UpdateProfileRequest;
import DoAn2026.UserService.Dto.Response.AvatarUploadSignatureResponse;
import DoAn2026.UserService.Dto.Response.HealthProfileResponse;
import DoAn2026.UserService.Dto.Response.MyProfileResponse;
import DoAn2026.UserService.Service.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiConstants.API_BASE + "/users/me")
@RequiredArgsConstructor
@Tag(name = "Hồ sơ của tôi", description = "Xem và cập nhật hồ sơ, ngôn ngữ, sức khỏe, ảnh đại diện. "
        + "Mọi API sửa dữ liệu yêu cầu đã hoàn thành thông tin lần đầu (onboarding).")
public class MyProfileController {

    private final ProfileService profileService;
    private final MessageTranslator translator;

    @GetMapping
    @Operation(summary = "Xem hồ sơ của tôi",
            description = "Gồm thông tin cá nhân, sức khỏe, liên hệ khẩn cấp. Hồ sơ chưa được tạo (vừa đăng ký xong) "
                    + "thì trả lỗi 3001, app thử lại sau 1-2 giây. onboardingCompleted=false thì hiện màn hình nhập thông tin lần đầu.")
    public ApiResponse<MyProfileResponse> getMyProfile() {
        return ApiResponse.success(profileService.getMyProfile(), translator.get("user.profile.get.success"));
    }

    @PostMapping("/onboarding")
    @Operation(summary = "Hoàn thành thông tin lần đầu",
            description = "Ngày sinh, sức khỏe và 1-5 liên hệ khẩn cấp. Chỉ gọi được một lần. "
                    + "Không chọn liên hệ mặc định thì liên hệ đầu tiên là mặc định.")
    public ApiResponse<MyProfileResponse> completeOnboarding(@Valid @RequestBody OnboardingRequest request) {
        return ApiResponse.success(profileService.completeOnboarding(request), translator.get("user.onboarding.success"));
    }

    @PatchMapping("/profile")
    @Operation(summary = "Cập nhật thông tin cá nhân và ngôn ngữ",
            description = "Chỉ gửi trường cần đổi; trường null được giữ nguyên. Gửi bio = \"\" để xóa tiểu sử. "
                    + "language (vi / en) thay cho PATCH /users/me/settings.")
    public ApiResponse<MyProfileResponse> updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
        // Chỉ đổi ngôn ngữ: giữ thông báo của API cài đặt cũ
        boolean languageOnly = request.getLanguage() != null && request.getDisplayName() == null
                && request.getDateOfBirth() == null && request.getBio() == null;
        String message = languageOnly ? "user.settings.update.success" : "user.profile.update.success";
        return ApiResponse.success(profileService.updateProfile(request), translator.get(message));
    }

    @PutMapping("/health")
    @Operation(summary = "Cập nhật thông tin sức khỏe",
            description = "Thay thế toàn bộ thông tin sức khỏe, kể cả danh sách bệnh lý. Chỉ chủ tài khoản xem được dữ liệu này.")
    public ApiResponse<HealthProfileResponse> updateHealth(@Valid @RequestBody HealthProfileRequest request) {
        return ApiResponse.success(profileService.updateHealth(request), translator.get("user.health.update.success"));
    }

    @PostMapping("/avatar/signature")
    @Operation(summary = "Lấy chữ ký upload ảnh đại diện",
            description = "App dùng chữ ký này để upload ảnh thẳng lên Cloudinary (jpg, jpeg, png, webp; tự cắt về 512x512), "
                    + "sau đó gọi PUT /users/me/avatar với publicId và secureUrl nhận được.")
    public ApiResponse<AvatarUploadSignatureResponse> createAvatarSignature() {
        return ApiResponse.success(profileService.createUploadSignature(), translator.get("user.avatar.signature.success"));
    }

    @PutMapping("/avatar")
    @Operation(summary = "Lưu ảnh đại diện", description = "Ảnh cũ (nếu có) bị xóa khỏi Cloudinary.")
    public ApiResponse<MyProfileResponse> updateAvatar(@Valid @RequestBody UpdateAvatarRequest request) {
        return ApiResponse.success(profileService.updateAvatar(request), translator.get("user.avatar.update.success"));
    }

    @DeleteMapping("/avatar")
    @Operation(summary = "Xóa ảnh đại diện")
    public ApiResponse<MyProfileResponse> deleteAvatar() {
        return ApiResponse.success(profileService.deleteAvatar(), translator.get("user.avatar.delete.success"));
    }
}
