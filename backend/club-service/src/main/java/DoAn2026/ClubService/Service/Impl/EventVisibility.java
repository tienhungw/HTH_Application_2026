package DoAn2026.ClubService.Service.Impl;

import DoAn2026.ClubService.Entity.ClubEvent;
import DoAn2026.ClubService.Entity.ClubMember;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.ClubService.Repository.ClubEventRepository;
import DoAn2026.ClubService.Service.ClubPermissionService;
import DoAn2026.Common.Exception.AppException;


/**
 * Nạp sự kiện mà người xem được phép thấy. Dùng chung cho phần ghi (ClubEventServiceImpl) và phần đọc
 * (ClubEventQueryServiceImpl) để luật xem sự kiện chỉ nằm một chỗ.
 */
final class EventVisibility {
    private EventVisibility() {}

    // Sự kiện của CLB khác hoặc không được xem đều trả NOT_FOUND: không lộ sự kiện chờ duyệt của người khác
    static ClubEvent loadVisible(ClubEventRepository eventRepository, ClubPermissionService permissionService,
                                 String clubId, String eventId, ClubMember viewer) {
        return eventRepository.findByIdAndClubId(eventId, clubId)
                .filter(e -> permissionService.canViewEvent(viewer, e))
                .orElseThrow(() -> new AppException(ClubErrorCode.EVENT_NOT_FOUND));
    }
}
