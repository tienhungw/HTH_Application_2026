package DoAn2026.SocialService.Job;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.SocialService.Repository.RunInvitationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/**
 * Chuyển EXPIRED các lời mời chạy đã quá hạn. API đồng ý/từ chối vẫn tự kiểm tra hạn, nên chạy thưa là đủ.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RunInvitationExpiryJob {

    private final RunInvitationRepository invitationRepository;
    private final Clock clock;

    @Scheduled(fixedDelayString = "PT5M", initialDelayString = "PT1M")
    @Transactional
    public void expire() {
        int expired = invitationRepository.expirePending(TimeUtils.now(clock));
        if (expired > 0) {
            log.info("Expired {} run invitation(s)", expired);
        }
    }
}
