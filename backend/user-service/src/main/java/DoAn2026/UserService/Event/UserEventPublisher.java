package DoAn2026.UserService.Event;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Event.EventPublisher;
import DoAn2026.Common.Event.Payload.UserPayloads.ProfileCompletedPayload;
import DoAn2026.Common.Event.Payload.UserPayloads.ProfileUpdatedPayload;
import DoAn2026.UserService.Entity.UserProfile;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Dựng payload và phát event của User. Luôn dùng publishAfterCommit để event chỉ đi ra
 * khi dữ liệu đã thực sự lưu; key là userId để giữ thứ tự event của từng người dùng.
 */
@Component
@RequiredArgsConstructor
public class UserEventPublisher {

    private final EventPublisher eventPublisher;

    // Auth nghe event này để bật cờ profileCompleted
    public void publishProfileCompleted(String userId) {
        eventPublisher.publishAfterCommit(KafkaTopics.USER_PROFILE_COMPLETED, userId.toString(),
                ProfileCompletedPayload.builder()
                        .userId(userId)
                        .completedAt(TimeUtils.now())
                        .build());
    }

    // Gửi giá trị hiện tại (sau khi đổi) để service khác chỉ cần ghi đè bản sao tên/avatar
    public void publishProfileUpdated(UserProfile profile) {
        eventPublisher.publishAfterCommit(KafkaTopics.USER_PROFILE_UPDATED, profile.getUserId().toString(),
                ProfileUpdatedPayload.builder()
                        .userId(profile.getUserId())
                        .displayName(profile.getDisplayName())
                        .avatarUrl(profile.getAvatarUrl())
                        .updatedAt(TimeUtils.now())
                        .build());
    }
}
