package DoAn2026.UserService.Event;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Enums.UserRole;
import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.Common.Event.IdempotentEventHandler;
import DoAn2026.Common.Event.Payload.AuthPayloads.AccountStatusChangedPayload;
import DoAn2026.Common.Event.Payload.AuthPayloads.ContactChangedPayload;
import DoAn2026.Common.Event.Payload.AuthPayloads.UserDeletedPayload;
import DoAn2026.Common.Event.Payload.AuthPayloads.UserRegisteredPayload;
import DoAn2026.Common.Media.CloudinaryClient;
import DoAn2026.UserService.Entity.UserProfile;
import DoAn2026.UserService.Enums.Language;
import DoAn2026.UserService.Exception.ProfileNotYetCreatedException;
import DoAn2026.UserService.Repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Đồng bộ bản sao email, sdt, trạng thái tài khoản từ Auth. User Service không có API sửa các trường này.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthEventListener {

    private static final String GROUP_ID = "user-service";
    private static final String FALLBACK_DISPLAY_NAME = "Runner";

    private final IdempotentEventHandler eventHandler;
    private final UserProfileRepository userProfileRepository;
    private final CloudinaryClient cloudinaryClient;

    @KafkaListener(topics = KafkaTopics.AUTH_USER_REGISTERED, groupId = GROUP_ID)
    public void onUserRegistered(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.AUTH_USER_REGISTERED, UserRegisteredPayload.class, payload -> {
            // Event gửi lại (eventId khác nhưng cùng người dùng) thì giữ nguyên hồ sơ đã có
            if (userProfileRepository.existsById(payload.getUserId())) {
                return;
            }
            UserProfile profile = UserProfile.builder()
                    .userId(payload.getUserId())
                    .displayName(displayNameOf(payload))
                    .email(payload.getEmail())
                    .phoneNumber(payload.getPhoneNumber())
                    .accountStatus(payload.getStatus())
                    .language(Language.VI)
                    // Admin không dùng các tính năng chạy bộ nên không cần onboarding
                    .onboardingCompletedAt(payload.getRole() == UserRole.ADMIN ? TimeUtils.now() : null)
                    .build();
            userProfileRepository.save(profile);
        });
    }

    @KafkaListener(topics = KafkaTopics.AUTH_ACCOUNT_STATUS_CHANGED, groupId = GROUP_ID)
    public void onAccountStatusChanged(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.AUTH_ACCOUNT_STATUS_CHANGED, AccountStatusChangedPayload.class,
                payload -> {
                    UserProfile profile = userProfileRepository.findById(payload.getUserId())
                            .orElseThrow(() -> new ProfileNotYetCreatedException(payload.getUserId()));
                    profile.setAccountStatus(payload.getToStatus());
                });
    }

    @KafkaListener(topics = KafkaTopics.AUTH_CONTACT_CHANGED, groupId = GROUP_ID)
    public void onContactChanged(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.AUTH_CONTACT_CHANGED, ContactChangedPayload.class, payload -> {
            UserProfile profile = userProfileRepository.findById(payload.getUserId())
                    .orElseThrow(() -> new ProfileNotYetCreatedException(payload.getUserId()));
            profile.setEmail(payload.getEmail());
            profile.setPhoneNumber(payload.getPhoneNumber());
        });
    }

    /**
     * Không cần thử lại khi hồ sơ không tồn tại: không có gì để xóa (hoặc đã xóa rồi).
     * Nếu auth.user-registered tới sau event này thì sẽ tạo ra hồ sơ "mồ côi"; trường hợp này
     * rất hiếm vì giữa đăng ký và xóa tài khoản luôn có khoảng thời gian dài.
     */
    @KafkaListener(topics = KafkaTopics.AUTH_USER_DELETED, groupId = GROUP_ID)
    public void onUserDeleted(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.AUTH_USER_DELETED, UserDeletedPayload.class, payload ->
                userProfileRepository.findById(payload.getUserId()).ifPresent(profile -> {
                    String avatarPublicId = profile.getAvatarPublicId();
                    // Cascade xóa sức khỏe, bệnh lý, liên hệ khẩn cấp
                    userProfileRepository.delete(profile);
                    // Hồ sơ chưa có avatar (null) thì không xóa gì
                    cloudinaryClient.deleteImageAfterCommit(avatarPublicId);
                }));
    }

    private static String displayNameOf(UserRegisteredPayload payload) {
        String name = payload.getDisplayName() == null ? "" : payload.getDisplayName().trim();
        // Phòng dữ liệu không qua validation của Auth: ràng buộc database yêu cầu 2-100 ký tự
        if (name.length() < 2) {
            return FALLBACK_DISPLAY_NAME;
        }
        return name.length() > 100 ? name.substring(0, 100) : name;
    }
}
