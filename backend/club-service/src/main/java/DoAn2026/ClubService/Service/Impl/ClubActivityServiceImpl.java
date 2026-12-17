package DoAn2026.ClubService.Service.Impl;

import DoAn2026.ClubService.Client.RunningClient;
import DoAn2026.ClubService.Dto.Activity.ClubActivityDtos.ClubActivityLeaderboardResponse;
import DoAn2026.ClubService.Dto.Activity.ClubActivityDtos.ClubActivityResponse;
import DoAn2026.ClubService.Dto.Activity.ClubActivityDtos.LeaderboardEntry;
import DoAn2026.ClubService.Dto.Activity.ClubActivityDtos.ShareActivityRequest;
import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubActivity;
import DoAn2026.ClubService.Entity.ClubMember;
import DoAn2026.ClubService.Enums.ClubPermission;
import DoAn2026.ClubService.Enums.ClubVisibility;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.ClubService.Repository.ClubActivityRepository;
import DoAn2026.ClubService.Repository.ClubActivityRepository.UserTotal;
import DoAn2026.ClubService.Service.ClubActivityService;
import DoAn2026.ClubService.Service.ClubPermissionService;
import DoAn2026.ClubService.Service.ClubUserCopyService;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.TextUtils;
import DoAn2026.Common.Utils.TimeUtils;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ClubActivityServiceImpl implements ClubActivityService {

    private final ClubActivityRepository activityRepository;
    private final ClubPermissionService permissionService;
    private final ClubUserCopyService userCopyService;
    private final RunningClient runningClient;
    private final Clock clock;

    /**
     * Thành viên chia sẻ buổi chạy của mình. Số liệu lấy từ Running (chỉ chủ buổi chạy đã kết thúc mới lấy được), lưu
     * thành bản chụp. Mỗi buổi chạy chia sẻ một lần cho mỗi CLB.
     */
    @Override
    @Transactional
    public ClubActivityResponse share(String clubId, ShareActivityRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        permissionService.requireActiveClub(clubId);
        ClubMember member = permissionService.require(clubId, me, ClubPermission.ACTIVITY_SHARE);
        String runId = request.getRunId();
        if (activityRepository.existsByClubIdAndRunId(clubId, runId)) {
            throw new AppException(ClubErrorCode.ACTIVITY_ALREADY_SHARED);
        }
        JsonNode summary = runningClient.shareSummary(runId, me);
        if (!me.equals(summary.path("ownerId").asText(null))) {
            throw new AppException(ClubErrorCode.RUN_NOT_SHAREABLE);
        }
        LocalDateTime startedAt = summary.hasNonNull("startedAt")
                ? TimeUtils.parse(summary.get("startedAt").asText()) : TimeUtils.now(clock);
        String title = TextUtils.trimToNull(request.getTitle());
        ClubActivity saved;
        try {
            saved = activityRepository.saveAndFlush(ClubActivity.builder()
                    .clubId(clubId)
                    .userId(me)
                    .runId(runId)
                    .title(title != null ? title : defaultTitle(startedAt))
                    .distanceMeters(Math.max(0, summary.path("distanceMeters").asLong()))
                    .durationSeconds(Math.max(0, summary.path("durationSeconds").asLong()))
                    .averagePaceSecondsPerKm(summary.hasNonNull("averagePaceSecondsPerKm")
                            ? summary.get("averagePaceSecondsPerKm").asInt() : null)
                    .startedAt(startedAt)
                    .polyline(TextUtils.trimToNull(summary.path("polyline").asText(null)))
                    .createdAt(TimeUtils.now(clock))
                    .build());
        } catch (DataIntegrityViolationException e) {
            // Bấm chia sẻ hai lần cùng lúc: ux_activities_club_run chặn lần sau
            throw new AppException(ClubErrorCode.ACTIVITY_ALREADY_SHARED);
        }
        return toResponse(saved, userCopyService.summaries(List.of(me)), member);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ClubActivityResponse> list(String clubId, int page, int size) {
        ClubMember viewer = requireViewer(clubId);
        Page<ClubActivity> activities = activityRepository.findByClubIdOrderByCreatedAtDescIdDesc(clubId,
                PageRequest.of(page, size));
        Map<String, UserSummaryResponse> users = activities.isEmpty() ? Map.of()
                : userCopyService.summaries(activities.getContent().stream().map(ClubActivity::getUserId).distinct().toList());
        return PageResponse.from(activities.map(a -> toResponse(a, users, viewer)));
    }

    // Xóa: người chia sẻ, hoặc Leader / Collaborator (gỡ nội dung không phù hợp)
    @Override
    @Transactional
    public void delete(String clubId, Long activityId) {
        String me = SecurityUtils.getCurrentUserId();
        ClubMember member = permissionService.requireMember(clubId, me);
        ClubActivity activity = activityRepository.findByIdAndClubId(activityId, clubId)
                .orElseThrow(() -> new AppException(ClubErrorCode.ACTIVITY_NOT_FOUND));
        if (!me.equals(activity.getUserId()) && !permissionService.has(member, ClubPermission.CONTENT_MANAGE)) {
            throw new AppException(ClubErrorCode.ACTIVITY_NOT_FOUND);
        }
        activityRepository.delete(activity);
    }

    /** Bảng xếp hạng theo tổng km các buổi đã chia sẻ trong kỳ WEEK (Thứ Hai–Chủ Nhật) hoặc MONTH chứa date. */
    @Override
    @Transactional(readOnly = true)
    public ClubActivityLeaderboardResponse leaderboard(String clubId, String period, LocalDate date) {
        requireViewer(clubId);
        LocalDate day = date != null ? date : TimeUtils.now(clock).toLocalDate();
        boolean month = "MONTH".equalsIgnoreCase(period);
        LocalDate from = month ? day.withDayOfMonth(1) : day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate toExclusive = month ? from.plusMonths(1) : from.plusWeeks(1);
        List<UserTotal> totals = activityRepository.totalsByUser(clubId, from.atStartOfDay(), toExclusive.atStartOfDay());
        Map<String, UserSummaryResponse> users = totals.isEmpty() ? Map.of()
                : userCopyService.summaries(totals.stream().map(UserTotal::getUserId).toList());
        List<LeaderboardEntry> entries = new ArrayList<>();
        long distance = 0;
        long duration = 0;
        long runs = 0;
        for (UserTotal total : totals) {
            distance += value(total.getDistance());
            duration += value(total.getDuration());
            runs += value(total.getRuns());
            entries.add(LeaderboardEntry.builder()
                    .rank(entries.size() + 1)
                    .user(users.get(total.getUserId()))
                    .distanceMeters(value(total.getDistance()))
                    .durationSeconds(value(total.getDuration()))
                    .runCount(value(total.getRuns()))
                    .build());
        }
        return ClubActivityLeaderboardResponse.builder()
                .period(month ? "MONTH" : "WEEK")
                .from(from)
                .to(toExclusive.minusDays(1))
                .totalDistanceMeters(distance)
                .totalDurationSeconds(duration)
                .totalRuns(runs)
                .entries(entries)
                .build();
    }

    /** CLB công khai: ai cũng xem được (trả null nếu không là thành viên); riêng tư: phải là thành viên. */
    private ClubMember requireViewer(String clubId) {
        String me = SecurityUtils.getCurrentUserId();
        Club club = permissionService.requireActiveClub(clubId);
        Optional<ClubMember> member = permissionService.findMembership(clubId, me);
        if (member.isEmpty() && club.getVisibility() != ClubVisibility.PUBLIC) {
            throw new AppException(ClubErrorCode.NOT_CLUB_MEMBER);
        }
        return member.orElse(null);
    }

    private ClubActivityResponse toResponse(ClubActivity a, Map<String, UserSummaryResponse> users, ClubMember viewer) {
        boolean deletable = viewer != null
                && (viewer.getUserId().equals(a.getUserId()) || permissionService.has(viewer, ClubPermission.CONTENT_MANAGE));
        return ClubActivityResponse.builder()
                .id(a.getId())
                .clubId(a.getClubId())
                .user(users.get(a.getUserId()))
                .runId(a.getRunId())
                .title(a.getTitle())
                .distanceMeters(a.getDistanceMeters())
                .durationSeconds(a.getDurationSeconds())
                .averagePaceSecondsPerKm(a.getAveragePaceSecondsPerKm())
                .startedAt(a.getStartedAt())
                .polyline(a.getPolyline())
                .createdAt(a.getCreatedAt())
                .deletable(deletable)
                .build();
    }

    // Tiêu đề mặc định theo giờ bắt đầu (giờ Việt Nam)
    static String defaultTitle(LocalDateTime startedAt) {
        int hour = startedAt.getHour();
        if (hour >= 4 && hour < 11) return "Chạy buổi sáng";
        if (hour >= 11 && hour < 13) return "Chạy buổi trưa";
        if (hour >= 13 && hour < 18) return "Chạy buổi chiều";
        return "Chạy buổi tối";
    }

    private static long value(Long v) {
        return v == null ? 0 : v;
    }
}
