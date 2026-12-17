package DoAn2026.ClubService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Client.SocialClient;
import DoAn2026.ClubService.Configuration.ClubServiceProperties.ClubProperties;
import DoAn2026.ClubService.Configuration.ClubServiceProperties.SuggestionProperties;
import DoAn2026.ClubService.Dto.Response.ClubStatisticsResponse;
import DoAn2026.ClubService.Dto.Response.ClubSuggestionResponse;
import DoAn2026.ClubService.Dto.Response.TopRunnerResponse;
import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Enums.ClubPermission;
import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Repository.ClubRepository;
import DoAn2026.ClubService.Repository.ClubStatisticsRepository.ClubUserPair;
import DoAn2026.ClubService.Repository.ClubStatisticsRepository.EventPhaseCount;
import DoAn2026.ClubService.Repository.ClubStatisticsRepository.ParticipationCount;
import DoAn2026.ClubService.Repository.ClubStatisticsRepository.RunnerTotal;
import DoAn2026.ClubService.Repository.ClubStatisticsRepository.SuggestionScore;
import DoAn2026.ClubService.Repository.ClubStatisticsRepository;
import DoAn2026.ClubService.Service.ClubInsightService;
import DoAn2026.ClubService.Service.ClubPermissionService;
import DoAn2026.ClubService.Service.ClubUserCopyService;
import DoAn2026.ClubService.Utils.StatsUtils;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.Common.Utils.TextUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Thuật toán đơn giản, đọc được: điểm = bạn bè là thành viên × trọng số + sự kiện gần đây × trọng số + bài đăng gần đây
 * × trọng số (một truy vấn CTE), chưa đủ thì bổ sung CLB công khai đông người nhất.
 */
/**
 * Thống kê CLB và gợi ý CLB cho người dùng. Gộp ClubStatisticsServiceImpl và ClubSuggestionServiceImpl.
 */
@Service
public class ClubInsightServiceImpl implements ClubInsightService {

    public static final String REASON_FRIENDS = "FRIENDS";
    public static final String REASON_ACTIVE = "ACTIVE";
    public static final String REASON_POPULAR = "POPULAR";
    static final int SAMPLE_FRIENDS = 3;
    static final int DESCRIPTION_LENGTH = 200;
    // "IN ()" không hợp lệ trong SQL: danh sách rỗng thay bằng một id không bao giờ tồn tại
    private static final List<String> NONE = List.of(Ids.NIL);
    static final int MEMBER_MONTHS = 6;
    static final int TOP_RUNNERS = 5;
    static final Duration RECENT = Duration.ofDays(30);

    private final ClubStatisticsRepository statisticsRepository;
    private final ClubRepository clubRepository;
    private final ClubPermissionService permissionService;
    private final ClubUserCopyService userCopyService;
    private final SocialClient socialClient;
    private final ClubProperties clubProperties;
    private final Clock clock;
    private final TransactionTemplate readOnly;

    public ClubInsightServiceImpl(ClubStatisticsRepository statisticsRepository,
                                  ClubRepository clubRepository,
                                  ClubPermissionService permissionService,
                                  ClubUserCopyService userCopyService,
                                  SocialClient socialClient,
                                  ClubProperties clubProperties,
                                  Clock clock,
                                  PlatformTransactionManager transactionManager) {
        this.statisticsRepository = statisticsRepository;
        this.clubRepository = clubRepository;
        this.permissionService = permissionService;
        this.userCopyService = userCopyService;
        this.socialClient = socialClient;
        this.clubProperties = clubProperties;
        this.clock = clock;
        this.readOnly = new TransactionTemplate(transactionManager);
        this.readOnly.setReadOnly(true);
    }

    /**
     * Hỏi Social danh sách bạn bè TRƯỚC khi mở transaction (không giữ kết nối database khi chờ HTTP).
     * Social lỗi thì SocialClient trả danh sách rỗng: vẫn có gợi ý ACTIVE / POPULAR.
     */
    @Override
    public List<ClubSuggestionResponse> suggest(int limit) {
        String me = SecurityUtils.getCurrentUserId();
        List<String> friendIds = socialClient.friendIds(me);
        return readOnly.execute(status -> build(me, friendIds, limit));
    }

    private List<ClubSuggestionResponse> build(String me, List<String> friendIds, int limit) {
        SuggestionProperties weights = clubProperties.getSuggestion();
        LocalDateTime now = TimeUtils.now(clock);
        List<String> friends = friendIds.isEmpty() ? NONE : friendIds;

        // clubId -> lý do, giữ thứ tự xếp hạng
        Map<String, String> picked = new LinkedHashMap<>();
        for (SuggestionScore row : statisticsRepository.scoreSuggestions(me, friends,
                now.minus(weights.getActivityWindow()), now.plus(weights.getActivityWindow()),
                weights.getFriendWeight(), weights.getEventWeight(), weights.getPostWeight(), limit)) {
            picked.put(row.getClubId(), row.getFriendCount().longValue() > 0 ? REASON_FRIENDS : REASON_ACTIVE);
        }
        if (picked.size() < limit) {
            List<String> exclude = picked.isEmpty() ? NONE : List.copyOf(picked.keySet());
            statisticsRepository.findPopularPublicClubIds(me, exclude, limit - picked.size())
                    .forEach(id -> picked.put(id, REASON_POPULAR));
        }
        if (picked.isEmpty()) {
            return List.of();
        }

        List<String> clubIds = List.copyOf(picked.keySet());
        Map<String, Club> clubs = new HashMap<>();
        clubRepository.findAllById(clubIds).forEach(c -> clubs.put(c.getId(), c));
        Map<String, BigDecimal> rates = participationRates(clubIds);

        // Bạn bè là thành viên của cả danh sách trong một truy vấn, tên lấy bằng một lần summaries
        Map<String, List<String>> friendsByClub = new HashMap<>();
        Set<String> sampleIds = new LinkedHashSet<>();
        if (!friendIds.isEmpty()) {
            for (ClubUserPair pair : statisticsRepository.findFriendMemberships(clubIds, friendIds)) {
                List<String> list = friendsByClub.computeIfAbsent(pair.getClubId(), k -> new ArrayList<>());
                list.add(pair.getUserId());
                if (list.size() <= SAMPLE_FRIENDS) {
                    sampleIds.add(pair.getUserId());
                }
            }
        }
        Map<String, UserSummaryResponse> users = sampleIds.isEmpty() ? Map.of() : userCopyService.summaries(sampleIds);

        List<ClubSuggestionResponse> result = new ArrayList<>();
        for (String clubId : clubIds) {
            Club club = clubs.get(clubId);
            if (club == null) {
                continue;
            }
            List<String> clubFriends = friendsByClub.getOrDefault(clubId, List.of());
            result.add(ClubSuggestionResponse.builder()
                    .id(clubId)
                    .name(club.getName())
                    .avatarUrl(club.getAvatarUrl())
                    .description(TextUtils.truncate(club.getDescription(), DESCRIPTION_LENGTH))
                    .visibility(club.getVisibility())
                    .publishedEventCount(club.getPublishedEventCount())
                    .participationRate(rates.get(clubId))
                    .friendCount(clubFriends.size())
                    .sampleFriends(clubFriends.stream().limit(SAMPLE_FRIENDS).map(users::get).filter(Objects::nonNull).toList())
                    .reason(picked.get(clubId))
                    .build());
        }
        return result;
    }

    // ---------- Thống kê của một CLB (trước đây ClubStatisticsService) ----------

    @Override
    @Transactional(readOnly = true)
    public ClubStatisticsResponse getStatistics(String clubId) {
        permissionService.require(clubId, SecurityUtils.getCurrentUserId(), ClubPermission.CLUB_VIEW);
        Club club = permissionService.requireActiveClub(clubId);
        LocalDateTime now = TimeUtils.now(clock);
        LocalDateTime recentSince = now.minus(RECENT);

        EventPhaseCount phases = statisticsRepository.countPublishedEventsByPhase(clubId, now);
        List<RunnerTotal> runners = statisticsRepository.findTopRunners(clubId, recentSince, TOP_RUNNERS);
        Map<String, UserSummaryResponse> users = runners.isEmpty() ? Map.of()
                : userCopyService.summaries(runners.stream().map(RunnerTotal::getUserId).toList());

        return ClubStatisticsResponse.builder()
                .foundedAt(club.getFoundedAt())
                .memberCount(club.getMemberCount())
                .roleCounts(StatsUtils.countsByKey(ClubRole.values(), statisticsRepository.countMembersByRole(clubId)))
                .newMembersLast30Days(statisticsRepository.countMembersJoinedSince(clubId, recentSince))
                .newMembersByMonth(StatsUtils.lastMonths(MEMBER_MONTHS, now, statisticsRepository.countMembersJoinedByMonth(
                        clubId, StatsUtils.monthsAgoStart(MEMBER_MONTHS, now))))
                .publishedEventCount(club.getPublishedEventCount())
                .ongoingEventCount(phases.getOngoing().longValue())
                .upcomingEventCount(phases.getUpcoming().longValue())
                .participationRate(participationRates(List.of(clubId)).get(clubId))
                .totalEventDistanceMeters(statisticsRepository.sumEventDistance(clubId))
                .topRunnersLast30Days(runners.stream().map(r -> TopRunnerResponse.builder()
                        .user(users.get(r.getUserId()))
                        .distanceMeters(r.getDistance().longValue())
                        .runCount(r.getRuns().intValue())
                        .build()).toList())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, BigDecimal> participationRates(Collection<String> clubIds) {
        Map<String, BigDecimal> result = new HashMap<>();
        if (clubIds.isEmpty()) {
            return result;
        }
        clubIds.forEach(id -> result.put(id, StatsUtils.percent(0, 0)));
        for (ParticipationCount row : statisticsRepository.countParticipation(clubIds)) {
            // Chưa có sự kiện đã đăng nào thì tỉ lệ = 0 (không phải "chưa xác định")
            BigDecimal rate = row.getEvents().longValue() == 0
                    ? StatsUtils.percent(0, 0)
                    : StatsUtils.percent(row.getParticipants().longValue(), row.getMembers().longValue());
            result.put(row.getClubId(), rate);
        }
        return result;
    }
}
