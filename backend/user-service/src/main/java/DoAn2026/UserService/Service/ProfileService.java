package DoAn2026.UserService.Service;

import DoAn2026.UserService.Dto.Request.HealthProfileRequest;
import DoAn2026.UserService.Dto.Request.OnboardingRequest;
import DoAn2026.UserService.Dto.Request.UpdateAvatarRequest;
import DoAn2026.UserService.Dto.Request.UpdateProfileRequest;
import DoAn2026.UserService.Dto.Response.AvatarUploadSignatureResponse;
import DoAn2026.UserService.Dto.Response.HealthProfileResponse;
import DoAn2026.UserService.Dto.Response.MedicalConditionResponse;
import DoAn2026.UserService.Dto.Response.MyProfileResponse;
import DoAn2026.UserService.Dto.Response.PublicProfileResponse;

import java.util.List;

public interface ProfileService {

    MyProfileResponse getMyProfile();

    MyProfileResponse completeOnboarding(OnboardingRequest request);

    MyProfileResponse updateProfile(UpdateProfileRequest request);

    HealthProfileResponse updateHealth(HealthProfileRequest request);


    PublicProfileResponse getPublicProfile(String userId);

    // ---------- Ảnh đại diện: app upload thẳng lên Cloudinary bằng chữ ký, rồi báo lại publicId/secureUrl ----------

    AvatarUploadSignatureResponse createUploadSignature();

    MyProfileResponse updateAvatar(UpdateAvatarRequest request);

    MyProfileResponse deleteAvatar();

    // Danh mục bệnh lý đang dùng, tên theo ngôn ngữ của request
    List<MedicalConditionResponse> getActiveConditions();
}
