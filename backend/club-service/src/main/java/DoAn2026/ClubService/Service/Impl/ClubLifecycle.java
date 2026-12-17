package DoAn2026.ClubService.Service.Impl;

import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubEvent;
import DoAn2026.ClubService.Enums.ClubNotificationType;
import DoAn2026.ClubService.Event.ClubEventPublisher;
import DoAn2026.ClubService.Repository.ClubEventParticipantRepository;
import DoAn2026.ClubService.Repository.ClubInvitationRepository;
import DoAn2026.ClubService.Repository.ClubJoinRequestRepository;
import DoAn2026.ClubService.Repository.ClubMemberRepository;
import DoAn2026.ClubService.Repository.ClubRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Xóa CLB và hủy sự kiện: dùng chung cho Leader (API 13, 33), admin (API 53, 56) và khi Leader xóa tài khoản,
 * để mọi đường đều dọn dữ liệu và báo cho thành viên giống nhau. Gọi trong transaction của nơi dùng.
 */
@Component
@RequiredArgsConstructor
public class ClubLifecycle {

    private final ClubRepository clubRepository;
    private final ClubMemberRepository memberRepository;
    private final ClubJoinRequestRepository joinRequestRepository;
    private final ClubInvitationRepository invitationRepository;
    private final ClubEventParticipantRepository participantRepository;
    private final ClubEventCleanup eventCleanup;
    private final ClubEventPublisher eventPublisher;

    /**
     * Xóa mềm: giữ dòng thành viên (lịch sử sự kiện còn hiển thị), hủy yêu cầu tham gia, lời mời và sự kiện đang mở.
     * Thành viên nhận CLUB_DELETED, trừ người xóa (actorId; admin không phải thành viên nên Leader cũng nhận).
     *
     * @param reason null khi Leader tự xóa (thông báo gửi lý do rỗng)
     */
    public void deleteClub(Club club, String actorId, String reason, LocalDateTime now) {
        List<String> members = memberRepository.findUserIdsByClubId(club.getId());
        club.markDeleted(now, reason);
        joinRequestRepository.cancelAllPendingOfClub(club.getId());
        invitationRepository.revokeAllPendingOfClub(club.getId(), now);
        eventCleanup.cancelOpenEvents(club.getId(), now);
        eventPublisher.notify(club, ClubNotificationType.CLUB_DELETED, actorId, members,
                Map.of("reason", reason == null ? "" : reason));
    }

    /**
     * Hủy sự kiện (trạng thái hợp lệ kiểm tra trong ClubEvent.cancel). Sự kiện đã đăng thì giảm published_event_count
     * và báo cho người tham gia; extraRecipients cho trường hợp admin hủy (báo thêm Leader).
     */
    public void cancelEvent(Club club, ClubEvent event, String actorId, String reason, LocalDateTime now,
                            Collection<String> extraRecipients) {
        boolean wasPublished = event.isPublished();
        event.cancel(actorId, reason, now);
        Set<String> recipients = new LinkedHashSet<>(extraRecipients);
        if (wasPublished) {
            clubRepository.addPublishedEventCount(club.getId(), -1);
            club.setPublishedEventCount(Math.max(0, club.getPublishedEventCount() - 1));
            recipients.addAll(participantRepository.findUserIdsByEventId(event.getId()));
        }
        eventPublisher.notify(club, ClubNotificationType.EVENT_CANCELLED, actorId, recipients,
                ClubEventServiceImpl.REFERENCE_CLUB_EVENT, event.getId().toString(),
                Map.of("eventName", event.getName(), "reason", reason));
    }
}
