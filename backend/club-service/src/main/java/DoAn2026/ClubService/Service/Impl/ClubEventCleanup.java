package DoAn2026.ClubService.Service.Impl;

import DoAn2026.ClubService.Repository.ClubEventParticipantRepository;
import DoAn2026.ClubService.Repository.ClubEventRepository;
import DoAn2026.ClubService.Repository.ClubRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Dọn dữ liệu sự kiện khi thành viên rời CLB, CLB bị xóa, tài khoản bị xóa. Gọi trong transaction của nơi dùng.
 * Mỗi việc là hai câu SQL (giảm bộ đếm rồi xóa dòng) thay vì tải từng sự kiện.
 */
@Component
@RequiredArgsConstructor
public class ClubEventCleanup {

    public static final String REASON_CLUB_DELETED = "CLUB_DELETED";

    private final ClubEventRepository eventRepository;
    private final ClubEventParticipantRepository participantRepository;
    private final ClubRepository clubRepository;

    // Rời / bị xóa khỏi CLB: bỏ khỏi sự kiện chưa bắt đầu; sự kiện đang diễn ra hoặc đã kết thúc giữ thành tích
    public void leaveUpcomingEvents(String clubId, String userId, LocalDateTime now) {
        participantRepository.decrementUpcomingOfClub(clubId, userId, now);
        participantRepository.deleteUpcomingOfClub(clubId, userId, now);
    }

    // Xóa tài khoản: bỏ khỏi mọi sự kiện chưa kết thúc; sự kiện đã kết thúc giữ thành tích ("người dùng đã xóa")
    public void leaveUnfinishedEvents(String userId, LocalDateTime now) {
        participantRepository.decrementUnfinished(userId, now);
        participantRepository.deleteUnfinished(userId, now);
    }

    // Xóa CLB: hủy sự kiện chờ duyệt và sự kiện đã đăng chưa kết thúc
    public void cancelOpenEvents(String clubId, LocalDateTime now) {
        int published = eventRepository.cancelUnfinishedPublished(clubId, REASON_CLUB_DELETED, now);
        eventRepository.cancelPending(clubId, REASON_CLUB_DELETED);
        if (published > 0) {
            clubRepository.addPublishedEventCount(clubId, -published);
        }
    }
}
