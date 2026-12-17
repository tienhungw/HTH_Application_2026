package DoAn2026.SocialService.Service;

import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.Common.Enums.UserRole;
import DoAn2026.Common.Event.Payload.AuthPayloads.AccountStatusChangedPayload;
import DoAn2026.Common.Event.Payload.AuthPayloads.UserRegisteredPayload;
import DoAn2026.Common.Event.Payload.UserPayloads.ProfileUpdatedPayload;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Exception.UserNotYetCopiedException;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Utils.TextUtils;
import DoAn2026.SocialService.Entity.SocialUser;
import DoAn2026.SocialService.Exception.SocialErrorCode;
import DoAn2026.SocialService.Repository.SocialUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Bản sao người dùng trong social_users: ghi từ event của Auth/User, đọc để hiển thị tên và avatar
 * bằng một truy vấn IN cho cả trang (không gọi User Service theo từng người).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserCopyService {

    private static final String FALLBACK_NAME = "Runner";

    private final SocialUserRepository userRepository;
    private final MessageTranslator translator;

    // ---------- Ghi từ event (gọi trong transaction của listener) ----------

    public void onRegistered(UserRegisteredPayload payload) {
        SocialUser user = userRepository.findById(payload.getUserId()).orElse(null);
        String name = TextUtils.trimToNull(payload.getDisplayName());
        if (user == null) {
            userRepository.save(SocialUser.builder()
                    .userId(payload.getUserId())
                    .displayName(name == null ? FALLBACK_NAME : TextUtils.preview(name, 100))
                    .role(payload.getRole() == null ? UserRole.USER : payload.getRole())
                    .accountStatus(payload.getStatus() == null ? AccountStatus.PENDING_VERIFICATION : payload.getStatus())
                    .build());
            return;
        }
        // Event giao lại sau khi đã có bản ghi (đổi trạng thái tới trước): chỉ bổ sung vai trò
        if (payload.getRole() != null) {
            user.setRole(payload.getRole());
        }
    }

    /**
     * Event đổi trạng thái có thể tới trước auth.user-registered (khác topic nên không giữ thứ tự):
     * ném exception để Kafka thử lại theo backoff.
     */
    public void onStatusChanged(AccountStatusChangedPayload payload) {
        SocialUser user = userRepository.findById(payload.getUserId())
                .orElseThrow(() -> new UserNotYetCopiedException(payload.getUserId()));
        if (user.isDeleted()) {
            return;
        }
        user.setAccountStatus(payload.getToStatus());
    }

    public void onProfileUpdated(ProfileUpdatedPayload payload) {
        SocialUser user = userRepository.findById(payload.getUserId())
                .orElseThrow(() -> new UserNotYetCopiedException(payload.getUserId()));
        String name = TextUtils.trimToNull(payload.getDisplayName());
        if (name != null) {
            user.setDisplayName(TextUtils.preview(name, 100));
        }
        user.setAvatarUrl(TextUtils.trimToNull(payload.getAvatarUrl()));
    }

    /**
     * Giữ bản ghi với trạng thái DELETED (không xóa) để tin nhắn cũ vẫn hiển thị "Người dùng đã xóa tài khoản".
     *
     * @return false nếu chưa từng có bản sao
     */
    public boolean onDeleted(String userId) {
        return userRepository.findById(userId).map(user -> {
            user.setAccountStatus(AccountStatus.DELETED);
            user.setAvatarUrl(null);
            return true;
        }).orElse(false);
    }

    // ---------- Đọc ----------

    public SocialUser requireExisting(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new AppException(SocialErrorCode.USER_NOT_FOUND));
    }

    // Chỉ người ACTIVE nhận lời mời và tin nhắn mới
    public SocialUser requireAvailable(String userId) {
        SocialUser user = requireExisting(userId);
        if (!user.isActive()) {
            throw new AppException(SocialErrorCode.USER_NOT_AVAILABLE);
        }
        return user;
    }

    public boolean isAvailable(String userId) {
        return userRepository.findById(userId).map(SocialUser::isActive).orElse(false);
    }

    public Map<String, SocialUser> load(Collection<String> userIds) {
        Map<String, SocialUser> result = new HashMap<>();
        userRepository.findAllById(userIds.stream().filter(Objects::nonNull).distinct().toList())
                .forEach(user -> result.put(user.getUserId(), user));
        return result;
    }

    // Một truy vấn IN cho cả trang; id không có bản sao hiển thị như người đã xóa tài khoản
    public Map<String, UserSummaryResponse> summaries(Collection<String> userIds) {
        Map<String, SocialUser> users = load(userIds);
        Map<String, UserSummaryResponse> result = new HashMap<>();
        for (String id : userIds) {
            if (id != null) {
                result.put(id, summaryOf(id, users.get(id)));
            }
        }
        return result;
    }

    public UserSummaryResponse summary(SocialUser user) {
        return summaryOf(user.getUserId(), user);
    }

    public String displayNameOf(SocialUser user) {
        return user == null || user.isDeleted() ? translator.get("social.user.deleted_name") : user.getDisplayName();
    }

    // user null (chưa có bản sao) hiển thị như người đã xóa tài khoản
    public UserSummaryResponse summaryOf(String userId, SocialUser user) {
        boolean hidden = user == null || user.isDeleted();
        return UserSummaryResponse.builder()
                .userId(userId)
                .displayName(displayNameOf(user))
                .avatarUrl(hidden ? null : user.getAvatarUrl())
                .build();
    }
}
