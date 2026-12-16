package DoAn2026.UserService.Mapper;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.UserService.Dto.Response.AdminUserDetailResponse;
import DoAn2026.UserService.Dto.Response.AdminUserSummaryResponse;
import DoAn2026.UserService.Dto.Response.EmergencyContactResponse;
import DoAn2026.UserService.Dto.Response.HealthProfileResponse;
import DoAn2026.UserService.Dto.Response.MedicalConditionResponse;
import DoAn2026.UserService.Dto.Response.MyProfileResponse;
import DoAn2026.UserService.Dto.Response.PublicProfileResponse;
import DoAn2026.UserService.Dto.Response.UserSummaryResponse;
import DoAn2026.UserService.Entity.EmergencyContact;
import DoAn2026.UserService.Entity.HealthProfile;
import DoAn2026.UserService.Entity.MedicalCondition;
import DoAn2026.UserService.Entity.UserProfile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Period;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Đổi entity sang DTO. Mỗi loại response chỉ lấy đúng các trường được phép lộ cho người xem đó.
 */
public final class UserMapper {
    private UserMapper() {}

    // Liên hệ mặc định đứng đầu, còn lại theo thứ tự thêm vào
    public static final Comparator<EmergencyContact> CONTACT_ORDER = Comparator
            .comparing(EmergencyContact::isDefault).reversed()
            .thenComparing(EmergencyContact::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()));

    public static MyProfileResponse toMyProfile(UserProfile profile, List<EmergencyContact> contacts, Locale locale) {
        return MyProfileResponse.builder()
                .userId(profile.getUserId())
                .displayName(profile.getDisplayName())
                .email(profile.getEmail())
                .phoneNumber(profile.getPhoneNumber())
                .avatarUrl(profile.getAvatarUrl())
                .dateOfBirth(profile.getDateOfBirth())
                .age(ageOf(profile.getDateOfBirth()))
                .bio(profile.getBio())
                .language(profile.getLanguage())
                .onboardingCompleted(profile.isOnboardingCompleted())
                .onboardingCompletedAt(profile.getOnboardingCompletedAt())
                .joinedAt(profile.getCreatedAt())
                .totalDistanceKm(toKm(profile.getTotalDistanceM()))
                .totalRuns(profile.getTotalRuns())
                .health(profile.getHealthProfile() == null ? null : toHealth(profile.getHealthProfile(), locale))
                .emergencyContacts(toContacts(contacts))
                .build();
    }

    public static HealthProfileResponse toHealth(HealthProfile health, Locale locale) {
        return HealthProfileResponse.builder()
                .gender(health.getGender())
                .heightCm(health.getHeightCm())
                .weightKg(health.getWeightKg())
                .hasMedicalCondition(health.isHasMedicalCondition())
                .conditions(health.getConditions().stream()
                        .map(c -> c.getCondition())
                        .sorted(Comparator.comparingInt(MedicalCondition::getDisplayOrder))
                        .map(c -> toCondition(c, locale))
                        .toList())
                .otherConditionNote(health.getOtherConditionNote())
                .hrAlertThreshold(health.getHrAlertThreshold() == null ? null : health.getHrAlertThreshold().intValue())
                .updatedAt(health.getUpdatedAt())
                .build();
    }

    public static MedicalConditionResponse toCondition(MedicalCondition condition, Locale locale) {
        return MedicalConditionResponse.builder()
                .code(condition.getCode())
                .name(condition.getLocalizedName(locale))
                .build();
    }

    public static EmergencyContactResponse toContact(EmergencyContact contact) {
        return EmergencyContactResponse.builder()
                .id(contact.getId())
                .contactName(contact.getContactName())
                .phoneNumber(contact.getPhoneNumber())
                .relationship(contact.getRelationship())
                .isDefault(contact.isDefault())
                .createdAt(contact.getCreatedAt())
                .build();
    }

    public static List<EmergencyContactResponse> toContacts(List<EmergencyContact> contacts) {
        return contacts.stream().sorted(CONTACT_ORDER).map(UserMapper::toContact).toList();
    }

    public static PublicProfileResponse toPublic(UserProfile profile) {
        return PublicProfileResponse.builder()
                .userId(profile.getUserId())
                .displayName(profile.getDisplayName())
                .avatarUrl(profile.getAvatarUrl())
                .bio(profile.getBio())
                .joinedAt(profile.getCreatedAt())
                .totalDistanceKm(toKm(profile.getTotalDistanceM()))
                .totalRuns(profile.getTotalRuns())
                .build();
    }

    public static AdminUserSummaryResponse toAdminSummary(UserProfile profile) {
        return AdminUserSummaryResponse.builder()
                .userId(profile.getUserId())
                .displayName(profile.getDisplayName())
                .email(profile.getEmail())
                .phoneNumber(profile.getPhoneNumber())
                .avatarUrl(profile.getAvatarUrl())
                .accountStatus(profile.getAccountStatus())
                .onboardingCompleted(profile.isOnboardingCompleted())
                .totalRuns(profile.getTotalRuns())
                .totalDistanceKm(toKm(profile.getTotalDistanceM()))
                .createdAt(profile.getCreatedAt())
                .build();
    }

    public static AdminUserDetailResponse toAdminDetail(UserProfile profile, long contactCount) {
        return AdminUserDetailResponse.builder()
                .userId(profile.getUserId())
                .displayName(profile.getDisplayName())
                .email(profile.getEmail())
                .phoneNumber(profile.getPhoneNumber())
                .avatarUrl(profile.getAvatarUrl())
                .accountStatus(profile.getAccountStatus())
                .onboardingCompleted(profile.isOnboardingCompleted())
                .totalRuns(profile.getTotalRuns())
                .totalDistanceKm(toKm(profile.getTotalDistanceM()))
                .createdAt(profile.getCreatedAt())
                .dateOfBirth(profile.getDateOfBirth())
                .age(ageOf(profile.getDateOfBirth()))
                .bio(profile.getBio())
                .language(profile.getLanguage())
                .onboardingCompletedAt(profile.getOnboardingCompletedAt())
                .emergencyContactCount((int) contactCount)
                .build();
    }

    public static UserSummaryResponse toSummary(UserProfile profile) {
        return UserSummaryResponse.builder()
                .userId(profile.getUserId())
                .displayName(profile.getDisplayName())
                .avatarUrl(profile.getAvatarUrl())
                .accountStatus(profile.getAccountStatus())
                .build();
    }

    // Tuổi tính theo ngày hiện tại ở Việt Nam (server có thể chạy UTC, lệch một ngày quanh nửa đêm)
    public static Integer ageOf(LocalDate dateOfBirth) {
        if (dateOfBirth == null) {
            return null;
        }
        return Period.between(dateOfBirth, LocalDate.now(ApiConstants.VIETNAM_ZONE)).getYears();
    }

    // Database lưu mét (số nguyên, cộng dồn không sai số); hiển thị km làm tròn 2 chữ số
    public static BigDecimal toKm(long meters) {
        return BigDecimal.valueOf(meters).divide(BigDecimal.valueOf(1000), 2, RoundingMode.HALF_UP);
    }
}
