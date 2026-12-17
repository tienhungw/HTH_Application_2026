package DoAn2026.ClubService.Service;

import DoAn2026.ClubService.Entity.ClubUser;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.ClubService.Repository.ClubUserRepository;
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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Bản sao người dùng trong club_users: ghi từ event của Auth/User, đọc để hiển thị tên và avatar
 * bằng một truy vấn IN cho cả trang (không gọi User Service theo từng người).
 */
@Service
@RequiredArgsConstructor
public class ClubUserCopyService {

    static final String FALLBACK_NAME = "Runner";
    // Giá trị lưu database khi xóa tài khoản; khi hiển thị luôn thay bằng câu đã dịch
    static final String DELETED_NAME = "Deleted user";
    private static final int NAME_MAX_LENGTH = 100;

    private final ClubUserRepository userRepository;
    private final MessageTranslator translator;

    // ---------- Ghi từ event (gọi trong transaction của listener) ----------

    public void onRegistered(UserRegisteredPayload payload) {
        if (userRepository.existsById(payload.getUserId())) {
            // Event giao lại: bản sao đã có, các event sau đã cập nhật đúng dữ liệu
            return;
        }
        String name = TextUtils.trimToNull(payload.getDisplayName());
        userRepository.save(ClubUser.builder()
                .userId(payload.getUserId())
                .displayName(name == null ? FALLBACK_NAME : TextUtils.truncate(name, NAME_MAX_LENGTH))
                .role(payload.getRole() == null ? UserRole.USER : payload.getRole())
                .accountStatus(payload.getStatus() == null ? AccountStatus.PENDING_VERIFICATION : payload.getStatus())
                .build());
    }

    /**
     * Khác topic với auth.user-registered nên có thể tới trước: ném exception để Kafka thử lại theo backoff.
     */
    public void onStatusChanged(AccountStatusChangedPayload payload) {
        ClubUser user = userRepository.findById(payload.getUserId())
                .orElseThrow(() -> new UserNotYetCopiedException(payload.getUserId()));
        if (!user.isDeleted()) {
            user.setAccountStatus(payload.getToStatus());
        }
    }

    public void onProfileUpdated(ProfileUpdatedPayload payload) {
        ClubUser user = userRepository.findById(payload.getUserId())
                .orElseThrow(() -> new UserNotYetCopiedException(payload.getUserId()));
        if (user.isDeleted()) {
            return;
        }
        String name = TextUtils.trimToNull(payload.getDisplayName());
        if (name != null) {
            user.setDisplayName(TextUtils.truncate(name, NAME_MAX_LENGTH));
        }
        user.setAvatarUrl(TextUtils.trimToNull(payload.getAvatarUrl()));
    }

    /**
     * Giữ bản ghi (khóa ngoại của thành viên, lời mời cũ) nhưng xóa tên và avatar thật.
     *
     * @return false nếu chưa từng có bản sao
     */
    public boolean onDeleted(String userId) {
        return userRepository.findById(userId).map(user -> {
            user.setAccountStatus(AccountStatus.DELETED);
            user.setDisplayName(DELETED_NAME);
            user.setAvatarUrl(null);
            return true;
        }).orElse(false);
    }

    // ---------- Đọc ----------

    // Chỉ người ACTIVE mới gửi yêu cầu, được mời, được duyệt vào CLB
    public ClubUser requireAvailable(String userId) {
        return userRepository.findById(userId)
                .filter(ClubUser::isActive)
                .orElseThrow(() -> new AppException(ClubErrorCode.USER_NOT_AVAILABLE));
    }

    public boolean isAvailable(String userId) {
        return userRepository.findById(userId).map(ClubUser::isActive).orElse(false);
    }

    // Một truy vấn IN cho cả trang; id không có bản sao hiển thị như người đã xóa tài khoản
    public Map<String, UserSummaryResponse> summaries(Collection<String> userIds) {
        Map<String, ClubUser> users = new HashMap<>();
        userRepository.findAllById(userIds.stream().filter(Objects::nonNull).distinct().toList())
                .forEach(user -> users.put(user.getUserId(), user));
        Map<String, UserSummaryResponse> result = new HashMap<>();
        for (String id : userIds) {
            if (id != null) {
                result.put(id, summaryOf(id, users.get(id)));
            }
        }
        return result;
    }

    public UserSummaryResponse summary(String userId) {
        return summaries(List.of(userId)).get(userId);
    }

    public String displayNameOf(String userId) {
        return summary(userId).getDisplayName();
    }

    private UserSummaryResponse summaryOf(String userId, ClubUser user) {
        boolean hidden = user == null || user.isDeleted();
        return UserSummaryResponse.builder()
                .userId(userId)
                .displayName(hidden ? translator.get("club.user.deleted_name") : user.getDisplayName())
                .avatarUrl(hidden ? null : user.getAvatarUrl())
                .build();
    }
}
