package DoAn2026.UserService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Media.CloudinaryClient;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.Common.Utils.TextUtils;
import DoAn2026.UserService.Configuration.UserProperties.CloudinaryProperties;
import DoAn2026.UserService.Configuration.UserProperties.EmergencyContactProperties;
import DoAn2026.UserService.Dto.Request.EmergencyContactRequest;
import DoAn2026.UserService.Dto.Request.HealthProfileRequest;
import DoAn2026.UserService.Dto.Request.OnboardingRequest;
import DoAn2026.UserService.Dto.Request.UpdateAvatarRequest;
import DoAn2026.UserService.Dto.Request.UpdateProfileRequest;
import DoAn2026.UserService.Dto.Response.AvatarUploadSignatureResponse;
import DoAn2026.UserService.Dto.Response.HealthProfileResponse;
import DoAn2026.UserService.Dto.Response.MedicalConditionResponse;
import DoAn2026.UserService.Dto.Response.MyProfileResponse;
import DoAn2026.UserService.Dto.Response.PublicProfileResponse;
import DoAn2026.UserService.Entity.EmergencyContact;
import DoAn2026.UserService.Entity.HealthProfile;
import DoAn2026.UserService.Entity.MedicalCondition;
import DoAn2026.UserService.Entity.UserMedicalCondition;
import DoAn2026.UserService.Entity.UserProfile;
import DoAn2026.UserService.Event.UserEventPublisher;
import DoAn2026.UserService.Exception.UserErrorCode;
import DoAn2026.UserService.Mapper.UserMapper;
import DoAn2026.UserService.Repository.EmergencyContactRepository;
import DoAn2026.UserService.Repository.MedicalConditionRepository;
import DoAn2026.UserService.Repository.UserProfileRepository;
import DoAn2026.UserService.Service.ProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Hồ sơ của người dùng: thông tin cá nhân, onboarding, sức khỏe, ảnh đại diện, ngôn ngữ, danh mục bệnh lý, hồ sơ
 * công khai. Gộp ProfileServiceImpl, AvatarServiceImpl, MedicalConditionServiceImpl và HealthProfileWriter.
 */
@Service
@RequiredArgsConstructor
public class ProfileServiceImpl implements ProfileService {

    static final String ALLOWED_FORMATS = "jpg,jpeg,png,webp";
    // Cloudinary tự cắt ảnh về 512x512 khi upload: không lưu ảnh gốc dung lượng lớn
    static final String TRANSFORMATION = "c_fill,w_512,h_512";

    private final ProfileLoader profileLoader;
    private final MedicalConditionRepository medicalConditionRepository;
    private final UserProfileRepository userProfileRepository;
    private final EmergencyContactRepository emergencyContactRepository;
    private final UserEventPublisher eventPublisher;
    private final EmergencyContactProperties contactProperties;
    private final CloudinaryClient cloudinaryClient;
    private final CloudinaryProperties cloudinaryProperties;

    @Override
    @Transactional(readOnly = true)
    public MyProfileResponse getMyProfile() {
        // Không yêu cầu onboarding: app dùng API này để biết có cần hiện màn hình nhập thông tin lần đầu không
        return toMyProfile(profileLoader.loadMineWithHealth());
    }

    /**
     * Nhập thông tin lần đầu: ngày sinh, sức khỏe, liên hệ khẩn cấp. Một transaction duy nhất
     * nên lỗi ở bất kỳ phần nào thì không lưu phần nào.
     */
    @Override
    @Transactional
    public MyProfileResponse completeOnboarding(OnboardingRequest request) {
        UserProfile profile = profileLoader.loadMineWithHealth();
        // Chặn gọi lại để event user.profile-completed chỉ phát đúng một lần
        if (profile.isOnboardingCompleted()) {
            throw new AppException(UserErrorCode.ONBOARDING_ALREADY_COMPLETED);
        }

        // Kiểm tra liên hệ trước khi sửa bất cứ thứ gì trên hồ sơ
        List<EmergencyContact> contacts = buildOnboardingContacts(profile, request.getEmergencyContacts());
        applyHealth(profile, request.getHealth());

        profile.setDateOfBirth(request.getDateOfBirth());
        profile.setBio(TextUtils.trimToNull(request.getBio()));
        profile.getEmergencyContacts().addAll(contacts);
        profile.setOnboardingCompletedAt(TimeUtils.now());
        // Flush để createdAt/updatedAt có giá trị khi dựng response và lỗi ràng buộc lộ ra ngay tại đây
        userProfileRepository.flush();

        eventPublisher.publishProfileCompleted(profile.getUserId());
        return UserMapper.toMyProfile(profile, profile.getEmergencyContacts(), LocaleContextHolder.getLocale());
    }

    @Override
    @Transactional
    public MyProfileResponse updateProfile(UpdateProfileRequest request) {
        UserProfile profile = profileLoader.loadMineOnboardedWithHealth();
        if (request.getDisplayName() == null && request.getDateOfBirth() == null && request.getBio() == null
                && request.getLanguage() == null) {
            throw new AppException(UserErrorCode.NO_FIELDS_TO_UPDATE);
        }

        boolean displayNameChanged = false;
        if (request.getDisplayName() != null) {
            String displayName = request.getDisplayName().trim();
            if (!displayName.equals(profile.getDisplayName())) {
                profile.setDisplayName(displayName);
                displayNameChanged = true;
            }
        }
        if (request.getDateOfBirth() != null) {
            profile.setDateOfBirth(request.getDateOfBirth());
        }
        if (request.getBio() != null) {
            // Chuỗi rỗng nghĩa là xóa tiểu sử
            profile.setBio(TextUtils.trimToNull(request.getBio()));
        }
        // Trước đây là PATCH /users/me/settings; ngôn ngữ không có bản sao ở service khác nên không phát event
        if (request.getLanguage() != null) {
            profile.setLanguage(request.getLanguage());
        }
        userProfileRepository.flush();

        // Chỉ báo các service khác khi tên thật sự đổi (họ giữ bản sao tên để hiển thị)
        if (displayNameChanged) {
            eventPublisher.publishProfileUpdated(profile);
        }
        return toMyProfile(profile);
    }

    @Override
    @Transactional
    public HealthProfileResponse updateHealth(HealthProfileRequest request) {
        UserProfile profile = profileLoader.loadMineOnboardedWithHealth();
        applyHealth(profile, request);
        userProfileRepository.flush();
        return UserMapper.toHealth(profile.getHealthProfile(), LocaleContextHolder.getLocale());
    }

    // ---------- Ảnh đại diện ----------

    /**
     * Chữ ký chỉ cho phép upload vào thư mục riêng của người dùng, đúng định dạng ảnh và kích thước;
     * apiSecret không bao giờ rời khỏi server.
     */
    @Override
    @Transactional(readOnly = true)
    public AvatarUploadSignatureResponse createUploadSignature() {
        UserProfile profile = profileLoader.loadMineOnboarded();
        return cloudinaryClient.sign(userFolder(profile), CloudinaryClient.RESOURCE_IMAGE, ALLOWED_FORMATS,
                Map.of("transformation", TRANSFORMATION), AvatarUploadSignatureResponse.builder().transformation(TRANSFORMATION));
    }

    @Override
    @Transactional
    public MyProfileResponse updateAvatar(UpdateAvatarRequest request) {
        UserProfile profile = profileLoader.loadMineOnboardedWithHealth();
        cloudinaryClient.requireConfigured();
        String publicId = request.getPublicId().trim();
        String secureUrl = request.getSecureUrl().trim();
        validateUploadedImage(profile, publicId, secureUrl);

        String oldPublicId = profile.getAvatarPublicId();
        profile.setAvatarPublicId(publicId);
        profile.setAvatarUrl(secureUrl);
        userProfileRepository.flush();

        if (oldPublicId != null && !oldPublicId.equals(publicId)) {
            cloudinaryClient.deleteImageAfterCommit(oldPublicId);
        }
        eventPublisher.publishProfileUpdated(profile);
        return toMyProfile(profile);
    }

    @Override
    @Transactional
    public MyProfileResponse deleteAvatar() {
        UserProfile profile = profileLoader.loadMineOnboardedWithHealth();
        String oldPublicId = profile.getAvatarPublicId();
        if (oldPublicId != null) {
            profile.setAvatarPublicId(null);
            profile.setAvatarUrl(null);
            userProfileRepository.flush();
            cloudinaryClient.deleteImageAfterCommit(oldPublicId);
            eventPublisher.publishProfileUpdated(profile);
        }
        return toMyProfile(profile);
    }

    // ---------- Danh mục bệnh lý ----------

    // Danh mục được cache ở repository (không phụ thuộc ngôn ngữ); dịch tên làm ở đây
    @Override
    public List<MedicalConditionResponse> getActiveConditions() {
        Locale locale = LocaleContextHolder.getLocale();
        return medicalConditionRepository.findByActiveTrueOrderByDisplayOrderAsc().stream()
                .map(c -> UserMapper.toCondition(c, locale))
                .toList();
    }

    // ---------- Hồ sơ công khai ----------

    @Override
    @Transactional(readOnly = true)
    public PublicProfileResponse getPublicProfile(String userId) {
        // Tài khoản bị khóa, chờ xác thực hay đã xóa đều trả "không tìm thấy", không tiết lộ lý do
        return userProfileRepository.findById(userId)
                .filter(UserProfile::isPubliclyVisible)
                .map(UserMapper::toPublic)
                .orElseThrow(() -> new AppException(UserErrorCode.USER_NOT_FOUND));
    }

    // ---------- Hỗ trợ ----------

    /**
     * Kiểm tra trước, ghi sau: lỗi ở bất kỳ bước nào thì hồ sơ chưa bị sửa gì.
     */
    private void applyHealth(UserProfile profile, HealthProfileRequest request) {
        boolean hasCondition = Boolean.TRUE.equals(request.getHasMedicalCondition());
        List<String> codes = normalizeCodes(request.getConditionCodes());
        String otherNote = TextUtils.trimToNull(request.getOtherConditionNote());

        // "Không có bệnh" thì không được kèm bệnh nào; "có bệnh" thì phải nói rõ là bệnh gì
        if (!hasCondition && (!codes.isEmpty() || otherNote != null)) {
            throw new AppException(UserErrorCode.MEDICAL_CONDITION_INCONSISTENT);
        }
        if (hasCondition && codes.isEmpty() && otherNote == null) {
            throw new AppException(UserErrorCode.MEDICAL_CONDITION_INCONSISTENT);
        }
        List<MedicalCondition> conditions = resolveConditions(codes);

        HealthProfile health = profile.getHealthProfile();
        if (health == null) {
            health = HealthProfile.builder()
                    .userId(profile.getUserId())
                    .userProfile(profile)
                    .build();
            profile.setHealthProfile(health);
        }
        health.setGender(request.getGender());
        health.setHeightCm(request.getHeightCm());
        health.setWeightKg(request.getWeightKg());
        health.setHasMedicalCondition(hasCondition);
        health.setOtherConditionNote(otherNote);
        health.setHrAlertThreshold(request.getHrAlertThreshold() == null ? null : request.getHrAlertThreshold().shortValue());
        replaceConditions(health, conditions);
    }

    /**
     * Cập nhật theo kiểu so sánh: giữ dòng đã có, xóa dòng bỏ chọn, thêm dòng mới. Không xóa hết
     * rồi thêm lại, vì Hibernate chạy INSERT trước DELETE trong một lần flush và sẽ trùng UNIQUE (user_id, condition_id).
     */
    private static void replaceConditions(HealthProfile health, List<MedicalCondition> conditions) {
        Set<Long> wanted = conditions.stream().map(MedicalCondition::getId).collect(Collectors.toSet());
        health.getConditions().removeIf(existing -> !wanted.contains(existing.conditionId()));

        Set<Long> existingIds = health.getConditions().stream()
                .map(UserMedicalCondition::conditionId)
                .collect(Collectors.toSet());
        for (MedicalCondition condition : conditions) {
            if (!existingIds.contains(condition.getId())) {
                health.getConditions().add(UserMedicalCondition.builder()
                        .healthProfile(health)
                        .condition(condition)
                        .build());
            }
        }
    }

    private List<MedicalCondition> resolveConditions(List<String> codes) {
        if (codes.isEmpty()) {
            return List.of();
        }
        Map<String, MedicalCondition> found = medicalConditionRepository.findByCodeInAndActiveTrue(codes).stream()
                .collect(Collectors.toMap(MedicalCondition::getCode, Function.identity()));
        List<String> invalid = codes.stream().filter(code -> !found.containsKey(code)).toList();
        if (!invalid.isEmpty()) {
            throw new AppException(UserErrorCode.MEDICAL_CONDITION_INVALID,
                    new Object[]{String.join(", ", invalid)}, Map.of("invalidCodes", invalid));
        }
        return codes.stream().map(found::get).toList();
    }

    // Bỏ phần tử rỗng và trùng, giữ thứ tự người dùng chọn
    private static List<String> normalizeCodes(List<String> codes) {
        if (codes == null) {
            return List.of();
        }
        return codes.stream()
                .filter(Objects::nonNull)
                .map(code -> code.trim().toUpperCase(Locale.ROOT))
                .filter(code -> !code.isEmpty())
                .distinct()
                .toList();
    }

    /**
     * App tự báo publicId/secureUrl nên phải kiểm tra: ảnh nằm trong thư mục của chính người dùng,
     * trên đúng tài khoản Cloudinary của hệ thống; không cho trỏ avatar tới URL tùy ý.
     * Giữ cách kiểm tra theo path của User (không giới hạn độ dài URL, không bắt buộc /image/upload/ như
     * CloudinaryClient.validateImage) để không đổi kết quả với link avatar đang được chấp nhận.
     */
    private void validateUploadedImage(UserProfile profile, String publicId, String secureUrl) {
        if (!publicId.startsWith(userFolder(profile) + "/")) {
            throw new AppException(UserErrorCode.INVALID_AVATAR);
        }
        try {
            URI uri = URI.create(secureUrl);
            String path = uri.getPath() == null ? "" : uri.getPath();
            boolean valid = CloudinaryClient.isCloudinaryHttps(secureUrl)
                    && path.contains("/" + cloudinaryProperties.getCloudName() + "/")
                    && path.contains(publicId);
            if (!valid) {
                throw new AppException(UserErrorCode.INVALID_AVATAR);
            }
        } catch (IllegalArgumentException e) {
            throw new AppException(UserErrorCode.INVALID_AVATAR);
        }
    }

    private String userFolder(UserProfile profile) {
        return cloudinaryProperties.getAvatarFolderPrefix() + "/" + profile.getUserId();
    }

    /**
     * Quy tắc liên hệ lúc onboarding: số không trùng nhau, không trùng số của chính người dùng;
     * đúng một mặc định (không chọn thì lấy liên hệ đầu tiên, chọn nhiều hơn một thì báo lỗi).
     */
    private List<EmergencyContact> buildOnboardingContacts(UserProfile profile, List<EmergencyContactRequest> requests) {
        if (requests.size() > contactProperties.getMax()) {
            throw new AppException(UserErrorCode.EMERGENCY_CONTACT_LIMIT_EXCEEDED, contactProperties.getMax());
        }
        Set<String> phones = new HashSet<>();
        List<String> normalizedPhones = new ArrayList<>();
        for (EmergencyContactRequest contact : requests) {
            String phone = EmergencyContactServiceImpl.normalizeContactPhone(profile, contact.getPhoneNumber());
            if (!phones.add(phone)) {
                throw new AppException(UserErrorCode.EMERGENCY_CONTACT_DUPLICATE_PHONE);
            }
            normalizedPhones.add(phone);
        }

        long defaultCount = requests.stream().filter(c -> Boolean.TRUE.equals(c.getIsDefault())).count();
        if (defaultCount > 1) {
            throw new AppException(UserErrorCode.EMERGENCY_CONTACT_DEFAULT_INVALID);
        }

        List<EmergencyContact> contacts = new ArrayList<>();
        for (int i = 0; i < requests.size(); i++) {
            EmergencyContactRequest request = requests.get(i);
            boolean isDefault = defaultCount == 1 ? Boolean.TRUE.equals(request.getIsDefault()) : i == 0;
            contacts.add(EmergencyContact.builder()
                    .userProfile(profile)
                    .contactName(request.getContactName().trim())
                    .phoneNumber(normalizedPhones.get(i))
                    .relationship(TextUtils.trimToNull(request.getRelationship()))
                    .isDefault(isDefault)
                    .build());
        }
        return contacts;
    }

    private MyProfileResponse toMyProfile(UserProfile profile) {
        List<EmergencyContact> contacts = emergencyContactRepository
                .findByUserProfileUserIdOrderByIsDefaultDescCreatedAtAsc(profile.getUserId());
        return UserMapper.toMyProfile(profile, contacts, LocaleContextHolder.getLocale());
    }
}
