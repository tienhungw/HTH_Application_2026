package DoAn2026.ClubService.Service;

import DoAn2026.ClubService.Dto.Response.AdminClubEventResponse;
import DoAn2026.ClubService.Dto.Response.ClubEventResponse;
import DoAn2026.ClubService.Dto.Response.EventRunResponse;
import DoAn2026.ClubService.Dto.Response.LeaderboardResponse;
import DoAn2026.ClubService.Dto.Response.MyClubEventResponse;
import DoAn2026.ClubService.Enums.ClubEventPhase;
import DoAn2026.ClubService.Enums.ClubEventStatus;
import DoAn2026.ClubService.Enums.ClubEventType;
import DoAn2026.Common.Dto.PageResponse;

import java.time.LocalDate;
import java.util.List;

/**
 * Sự kiện CLB, phần đọc: sự kiện mình đã tham gia, sự kiện nổi bật (trang chủ), sự kiện trong một CLB
 * (danh sách, chi tiết, bảng xếp hạng, buổi chạy của tôi) và admin xem sự kiện của mọi CLB.
 */
public interface ClubEventQueryService {

    // Kèm thứ hạng hiện tại của mình ở từng sự kiện
    PageResponse<MyClubEventResponse> getMyEvents(ClubEventPhase phase, int page, int size);

    // Sự kiện của CLB mình trước, không đủ thì bổ sung sự kiện đông người của CLB công khai
    List<ClubEventResponse> getHighlights(int limit);

    // Khám phá sự kiện mọi CLB mình xem được (công khai hoặc mình là thành viên): lọc tham gia, giai đoạn, ngày, tên
    PageResponse<ClubEventResponse> browse(Boolean joined, ClubEventPhase phase, LocalDate from, LocalDate to,
                                           String keyword, int page, int size);

    // ---------- Sự kiện trong một CLB ----------

    PageResponse<ClubEventResponse> getEvents(String clubId, ClubEventStatus status, ClubEventPhase phase,
                                              ClubEventType type, int page, int size);

    ClubEventResponse getEvent(String clubId, String eventId);

    LeaderboardResponse getLeaderboard(String clubId, String eventId, int page, int size);

    List<EventRunResponse> getMyRuns(String clubId, String eventId);

    // ---------- Admin hệ thống xem sự kiện của mọi CLB ----------

    PageResponse<AdminClubEventResponse> searchForAdmin(ClubEventStatus status, ClubEventType type, ClubEventPhase phase,
                                                        String clubId, String keyword, int page, int size);
}
