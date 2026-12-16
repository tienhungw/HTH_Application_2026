package DoAn2026.UserService.Service.Impl;

import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.UserService.Entity.UserProfile;
import DoAn2026.UserService.Exception.UserErrorCode;
import DoAn2026.UserService.Repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Tải hồ sơ của người đang đăng nhập và áp các điều kiện chung cho API "của tôi".
 */
@Component
@RequiredArgsConstructor
class ProfileLoader {

    private final UserProfileRepository userProfileRepository;

    /**
     * Hồ sơ được tạo khi nhận event auth.user-registered; người dùng vừa xác thực có thể gọi API
     * trước khi event tới, khi đó trả PROFILE_NOT_READY để app thử lại sau 1-2 giây.
     */
    UserProfile loadMine() {
        return userProfileRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new AppException(UserErrorCode.PROFILE_NOT_READY));
    }

    // Kèm sức khỏe và bệnh lý trong một truy vấn
    UserProfile loadMineWithHealth() {
        return userProfileRepository.findWithHealthByUserId(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new AppException(UserErrorCode.PROFILE_NOT_READY));
    }

    // Các API sửa dữ liệu chỉ mở sau khi đã nhập thông tin lần đầu
    UserProfile loadMineOnboarded() {
        return requireOnboarded(loadMine());
    }

    UserProfile loadMineOnboardedWithHealth() {
        return requireOnboarded(loadMineWithHealth());
    }

    private static UserProfile requireOnboarded(UserProfile profile) {
        if (!profile.isOnboardingCompleted()) {
            throw new AppException(UserErrorCode.ONBOARDING_REQUIRED);
        }
        return profile;
    }
}
