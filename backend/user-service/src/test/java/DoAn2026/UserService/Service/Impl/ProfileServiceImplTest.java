package DoAn2026.UserService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Media.CloudinaryClient;
import DoAn2026.UserService.Configuration.UserProperties.CloudinaryProperties;
import DoAn2026.UserService.Configuration.UserProperties.EmergencyContactProperties;
import DoAn2026.UserService.Dto.Request.EmergencyContactRequest;
import DoAn2026.UserService.Dto.Request.HealthProfileRequest;
import DoAn2026.UserService.Dto.Response.HealthProfileResponse;
import DoAn2026.UserService.Dto.Request.OnboardingRequest;
import DoAn2026.UserService.Dto.Request.UpdateProfileRequest;
import DoAn2026.UserService.Dto.Response.MyProfileResponse;
import DoAn2026.UserService.Entity.EmergencyContact;
import DoAn2026.UserService.Entity.UserProfile;
import DoAn2026.UserService.Enums.Gender;
import DoAn2026.UserService.Enums.Language;
import DoAn2026.UserService.Event.UserEventPublisher;
import DoAn2026.UserService.Exception.UserErrorCode;
import DoAn2026.UserService.Repository.EmergencyContactRepository;
import DoAn2026.UserService.Repository.MedicalConditionRepository;
import DoAn2026.UserService.Repository.UserProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProfileServiceImplTest {

    private static final String USER_ID = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee";

    @Mock
    private ProfileLoader profileLoader;
    @Mock
    private MedicalConditionRepository medicalConditionRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private EmergencyContactRepository emergencyContactRepository;
    @Mock
    private UserEventPublisher eventPublisher;
    @Mock
    private CloudinaryClient cloudinaryClient;

    private ProfileServiceImpl profileService;
    private UserProfile profile;

    @BeforeEach
    void setUp() {
        profileService = new ProfileServiceImpl(profileLoader, medicalConditionRepository, userProfileRepository,
                emergencyContactRepository, eventPublisher, new EmergencyContactProperties(), cloudinaryClient,
                new CloudinaryProperties());
        profile = UserProfile.builder()
                .userId(USER_ID)
                .displayName("Runner")
                .email("runner@gmail.com")
                .phoneNumber("+84912345678")
                .accountStatus(AccountStatus.ACTIVE)
                .language(Language.VI)
                .build();
    }

    @Test
    void onboarding_withoutDefaultContact_makesFirstContactDefault() {
        when(profileLoader.loadMineWithHealth()).thenReturn(profile);

        MyProfileResponse response = profileService.completeOnboarding(onboarding(
                contact("Mẹ", "0987654321", null),
                contact("Bố", "0977777777", null)));

        List<EmergencyContact> contacts = profile.getEmergencyContacts();
        assertThat(contacts).hasSize(2);
        assertThat(contacts.get(0).isDefault()).isTrue();
        assertThat(contacts.get(1).isDefault()).isFalse();
        // Số điện thoại được chuẩn hóa trước khi lưu
        assertThat(contacts.get(0).getPhoneNumber()).isEqualTo("+84987654321");
        assertThat(response.isOnboardingCompleted()).isTrue();
        assertThat(profile.getHealthProfile()).isNotNull();
        verify(eventPublisher).publishProfileCompleted(USER_ID);
    }

    @Test
    void onboarding_twoDefaultContacts_isRejected() {
        when(profileLoader.loadMineWithHealth()).thenReturn(profile);

        assertErrorCode(() -> profileService.completeOnboarding(onboarding(
                        contact("Mẹ", "0987654321", true),
                        contact("Bố", "0977777777", true))),
                UserErrorCode.EMERGENCY_CONTACT_DEFAULT_INVALID);

        assertThat(profile.isOnboardingCompleted()).isFalse();
        verify(eventPublisher, never()).publishProfileCompleted(any());
    }

    @Test
    void onboarding_noConditionButCodesGiven_isInconsistent() {
        when(profileLoader.loadMineWithHealth()).thenReturn(profile);
        OnboardingRequest request = onboarding(contact("Mẹ", "0987654321", null));
        request.getHealth().setHasMedicalCondition(false);
        request.getHealth().setConditionCodes(List.of("ASTHMA"));

        assertErrorCode(() -> profileService.completeOnboarding(request), UserErrorCode.MEDICAL_CONDITION_INCONSISTENT);
        assertThat(profile.getHealthProfile()).isNull();
    }

    @Test
    void onboarding_hasConditionButNothingSpecified_isInconsistent() {
        when(profileLoader.loadMineWithHealth()).thenReturn(profile);
        OnboardingRequest request = onboarding(contact("Mẹ", "0987654321", null));
        request.getHealth().setHasMedicalCondition(true);
        request.getHealth().setOtherConditionNote("   ");

        assertErrorCode(() -> profileService.completeOnboarding(request), UserErrorCode.MEDICAL_CONDITION_INCONSISTENT);
    }

    @Test
    void onboarding_calledTwice_isRejected() {
        profile.setOnboardingCompletedAt(TimeUtils.now());
        when(profileLoader.loadMineWithHealth()).thenReturn(profile);

        assertErrorCode(() -> profileService.completeOnboarding(onboarding(contact("Mẹ", "0987654321", null))),
                UserErrorCode.ONBOARDING_ALREADY_COMPLETED);
        verify(eventPublisher, never()).publishProfileCompleted(any());
    }

    @Test
    void onboarding_contactWithOwnPhone_isRejected() {
        when(profileLoader.loadMineWithHealth()).thenReturn(profile);

        assertErrorCode(() -> profileService.completeOnboarding(onboarding(contact("Tôi", "0912 345 678", null))),
                UserErrorCode.EMERGENCY_CONTACT_SAME_AS_OWN_PHONE);
    }

    @Test
    void updateProfile_languageOnly_replacesSettingsApi() {
        profile.setOnboardingCompletedAt(TimeUtils.now());
        when(profileLoader.loadMineOnboardedWithHealth()).thenReturn(profile);

        MyProfileResponse response = profileService.updateProfile(UpdateProfileRequest.builder().language(Language.EN).build());

        assertThat(profile.getLanguage()).isEqualTo(Language.EN);
        assertThat(response.getLanguage()).isEqualTo(Language.EN);
        // Ngôn ngữ không có bản sao ở service khác: không phát user.profile-updated
        verify(eventPublisher, never()).publishProfileUpdated(any());
    }

    @Test
    void updateProfile_noFields_isRejected() {
        profile.setOnboardingCompletedAt(TimeUtils.now());
        when(profileLoader.loadMineOnboardedWithHealth()).thenReturn(profile);

        assertErrorCode(() -> profileService.updateProfile(new UpdateProfileRequest()), UserErrorCode.NO_FIELDS_TO_UPDATE);
    }

    @Test
    void profileWithoutPhone_fromSocialSignUp_mapsToNullAndOnboardingAcceptsContacts() {
        // Tài khoản tạo bằng Google/Facebook chưa có số điện thoại (Prompt 1)
        profile.setPhoneNumber(null);
        when(profileLoader.loadMineWithHealth()).thenReturn(profile);

        assertThat(profileService.getMyProfile().getPhoneNumber()).isNull();
        MyProfileResponse response = profileService.completeOnboarding(onboarding(contact("Mẹ", "0987654321", true)));
        assertThat(response.getEmergencyContacts()).hasSize(1);
    }

    @Test
    void medicalConditions_areTranslatedFromRepository() {
        when(medicalConditionRepository.findByActiveTrueOrderByDisplayOrderAsc()).thenReturn(List.of());

        assertThat(profileService.getActiveConditions()).isEmpty();
        verify(medicalConditionRepository).findByActiveTrueOrderByDisplayOrderAsc();
    }

    @Test
    void updateHealth_savesUserHeartRateThreshold_andNullMeansAuto() {
        when(profileLoader.loadMineOnboardedWithHealth()).thenReturn(profile);
        HealthProfileRequest.HealthProfileRequestBuilder base = HealthProfileRequest.builder()
                .gender(Gender.FEMALE)
                .heightCm(new BigDecimal("160.0"))
                .weightKg(new BigDecimal("52.0"))
                .hasMedicalCondition(false);

        HealthProfileResponse set = profileService.updateHealth(base.hrAlertThreshold(165).build());
        assertThat(set.getHrAlertThreshold()).isEqualTo(165);
        assertThat(profile.getHealthProfile().getHrAlertThreshold()).isEqualTo((short) 165);

        HealthProfileResponse cleared = profileService.updateHealth(base.hrAlertThreshold(null).build());
        assertThat(cleared.getHrAlertThreshold()).isNull();
        assertThat(profile.getHealthProfile().getHrAlertThreshold()).isNull();
    }

    private static OnboardingRequest onboarding(EmergencyContactRequest... contacts) {
        return OnboardingRequest.builder()
                .dateOfBirth(LocalDate.of(2000, 5, 20))
                .bio("  Mê chạy bộ  ")
                .health(HealthProfileRequest.builder()
                        .gender(Gender.MALE)
                        .heightCm(new BigDecimal("170.5"))
                        .weightKg(new BigDecimal("65.0"))
                        .hasMedicalCondition(false)
                        .build())
                .emergencyContacts(List.of(contacts))
                .build();
    }

    private static EmergencyContactRequest contact(String name, String phone, Boolean isDefault) {
        return EmergencyContactRequest.builder().contactName(name).phoneNumber(phone).isDefault(isDefault).build();
    }

    private static void assertErrorCode(Runnable action, UserErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(expected);
    }
}
