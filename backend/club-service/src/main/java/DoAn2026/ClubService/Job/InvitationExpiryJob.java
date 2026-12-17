package DoAn2026.ClubService.Job;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Repository.ClubInvitationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/**
 * Chuyển lời mời quá hạn sang EXPIRED. Trong lúc chờ job, API đã hiển thị EXPIRED theo expiresAt
 * nên chạy mỗi giờ là đủ; một câu UPDATE thay vì tải từng lời mời.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InvitationExpiryJob {

    private final ClubInvitationRepository invitationRepository;
    private final Clock clock;

    @Scheduled(cron = "0 0 * * * *", zone = "Asia/Ho_Chi_Minh")
    @Transactional
    public void expireOverdue() {
        int expired = invitationRepository.expireOverdue(TimeUtils.now(clock));
        if (expired > 0) {
            log.info("Expired {} club invitation(s)", expired);
        }
    }
}
