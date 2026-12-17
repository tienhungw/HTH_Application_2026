package DoAn2026.ClubService.Service;

import DoAn2026.ClubService.Dto.Activity.ClubActivityDtos.ClubActivityLeaderboardResponse;
import DoAn2026.ClubService.Dto.Activity.ClubActivityDtos.ClubActivityResponse;
import DoAn2026.ClubService.Dto.Activity.ClubActivityDtos.ShareActivityRequest;
import DoAn2026.Common.Dto.PageResponse;

import java.time.LocalDate;

/**
 * "Hoạt động" của CLB: thành viên chia sẻ buổi chạy của mình lên CLB; xem dòng hoạt động và bảng xếp hạng theo kỳ.
 * Xem: CLB công khai thì ai cũng xem được, CLB riêng tư chỉ thành viên.
 */
public interface ClubActivityService {

    ClubActivityResponse share(String clubId, ShareActivityRequest request);

    PageResponse<ClubActivityResponse> list(String clubId, int page, int size);

    void delete(String clubId, Long activityId);

    ClubActivityLeaderboardResponse leaderboard(String clubId, String period, LocalDate date);
}
