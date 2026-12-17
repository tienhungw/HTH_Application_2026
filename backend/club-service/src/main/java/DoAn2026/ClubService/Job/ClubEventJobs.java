package DoAn2026.ClubService.Job;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Repository.ClubEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/**
 * Sự kiện chờ duyệt mà đã tới giờ bắt đầu thì không còn duyệt được: chuyển EXPIRED. Không cần job cho
 * "đang diễn ra / đã kết thúc" vì phase tính từ thời gian.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ClubEventJobs {

    private final ClubEventRepository eventRepository;
    private final Clock clock;

    @Scheduled(fixedDelayString = "PT5M", initialDelayString = "PT1M")
    @Transactional
    public void expireOverduePending() {
        int expired = eventRepository.expireOverduePending(TimeUtils.now(clock));
        if (expired > 0) {
            log.info("Expired {} club event(s) still pending approval at their start time", expired);
        }
    }
}
