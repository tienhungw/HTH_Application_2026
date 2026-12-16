package DoAn2026.UserService.Service.Impl;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.UserService.Dto.Response.BodyMetricsResponse;
import DoAn2026.UserService.Dto.Response.EmergencyContactResponse;
import DoAn2026.UserService.Dto.Response.UserSummaryResponse;
import DoAn2026.UserService.Entity.HealthProfile;
import DoAn2026.UserService.Entity.MedicalCondition;
import DoAn2026.UserService.Entity.UserProfile;
import DoAn2026.UserService.Exception.UserErrorCode;
import DoAn2026.UserService.Mapper.UserMapper;
import DoAn2026.UserService.Repository.EmergencyContactRepository;
import DoAn2026.UserService.Repository.UserProfileRepository;
import DoAn2026.UserService.Service.InternalUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InternalUserServiceImpl implements InternalUserService {

    private final UserProfileRepository userProfileRepository;
    private final EmergencyContactRepository emergencyContactRepository;

    @Override
    @Transactional(readOnly = true)
    public BodyMetricsResponse getBodyMetrics(String userId) {
        UserProfile profile = userProfileRepository.findWithHealthByUserId(userId)
                .orElseThrow(() -> new AppException(UserErrorCode.USER_NOT_FOUND));
        HealthProfile health = profile.getHealthProfile();
        if (health == null) {
            throw new AppException(UserErrorCode.HEALTH_PROFILE_NOT_FOUND);
        }
        return BodyMetricsResponse.builder()
                .userId(userId)
                .gender(health.getGender())
                .heightCm(health.getHeightCm())
                .weightKg(health.getWeightKg())
                .dateOfBirth(profile.getDateOfBirth())
                .age(UserMapper.ageOf(profile.getDateOfBirth()))
                .conditionCodes(health.getConditions().stream()
                        .map(c -> c.getCondition())
                        .sorted(Comparator.comparingInt(MedicalCondition::getDisplayOrder))
                        .map(MedicalCondition::getCode)
                        .toList())
                .hrAlertThreshold(health.getHrAlertThreshold() == null ? null : health.getHrAlertThreshold().intValue())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public EmergencyContactResponse getDefaultEmergencyContact(String userId) {
        return emergencyContactRepository.findByUserProfileUserIdAndIsDefaultTrue(userId)
                .map(UserMapper::toContact)
                .orElseThrow(() -> new AppException(UserErrorCode.EMERGENCY_CONTACT_NOT_FOUND));
    }

    // Id không tồn tại thì bỏ qua, để service gọi không bị hỏng cả danh sách vì một người đã xóa tài khoản
    @Override
    @Transactional(readOnly = true)
    public List<UserSummaryResponse> getSummaries(List<String> userIds) {
        return userProfileRepository.findByUserIdIn(userIds.stream().distinct().toList()).stream()
                .map(UserMapper::toSummary)
                .toList();
    }
}
