package DoAn2026.ClubService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Configuration.ClubServiceProperties.CloudinaryProperties;
import DoAn2026.ClubService.Dto.Request.DeleteClubRequest;
import DoAn2026.ClubService.Dto.Request.UpdateClubRequest;
import DoAn2026.ClubService.Dto.Response.AdminClubDetailResponse;
import DoAn2026.ClubService.Dto.Response.AdminClubStatisticsResponse;
import DoAn2026.ClubService.Dto.Response.AdminClubSummaryResponse;
import DoAn2026.ClubService.Dto.Response.ClubDetailResponse;
import DoAn2026.ClubService.Dto.Response.ClubSummaryResponse;
import DoAn2026.ClubService.Dto.Response.UserClubStatsResponse;
import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubJoinRequest;
import DoAn2026.ClubService.Entity.ClubMember;
import DoAn2026.ClubService.Enums.ClubEventStatus;
import DoAn2026.ClubService.Enums.ClubEventType;
import DoAn2026.ClubService.Enums.ClubNotificationType;
import DoAn2026.ClubService.Enums.ClubRequestStatus;
import DoAn2026.ClubService.Enums.ClubPermission;
import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Enums.ClubStatus;
import DoAn2026.ClubService.Enums.ClubVisibility;
import DoAn2026.ClubService.Enums.JoinRequestStatus;
import DoAn2026.ClubService.Event.ClubEventPublisher;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.ClubService.Mapper.ClubMapper;
import DoAn2026.ClubService.Repository.ClubJoinRequestRepository;
import DoAn2026.ClubService.Repository.ClubMemberRepository;
import DoAn2026.ClubService.Repository.ClubRepository;
import DoAn2026.ClubService.Repository.ClubRequestRepository;
import DoAn2026.ClubService.Repository.ClubSpecifications;
import DoAn2026.ClubService.Repository.ClubStatisticsRepository.PendingCount;
import DoAn2026.ClubService.Repository.ClubStatisticsRepository;
import DoAn2026.ClubService.Service.ClubPermissionService;
import DoAn2026.ClubService.Service.ClubService;
import DoAn2026.ClubService.Service.ClubUserCopyService;
import DoAn2026.ClubService.Utils.StatsUtils;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UploadSignatureResponse;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Exception.FieldValidationException;
import DoAn2026.Common.Media.CloudinaryClient;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.TextUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * CLB: tìm kiếm, xem, sửa, xóa (Leader) và quản trị hệ thống (admin). Gộp ClubServiceImpl và AdminClubServiceImpl;
 * ClubLifecycle, ClubViewAssembler là lớp phụ trợ package-private.
 */
@Service
@RequiredArgsConstructor
public class ClubServiceImpl implements ClubService {

    // Tên tham số sortBy của API -> tên trường entity
    static final Map<String, String> SORT_FIELDS = Map.of(
            "memberCount", "memberCount",
            "foundedAt", "foundedAt",
            "name", "name",
            "publishedEventCount", "publishedEventCount");

    static final int CLUB_MONTHS = 12;

    private final ClubRepository clubRepository;
    private final ClubMemberRepository memberRepository;
    private final ClubJoinRequestRepository joinRequestRepository;
    private final ClubPermissionService permissionService;
    private final ClubUserCopyService userCopyService;
    private final ClubViewAssembler viewAssembler;
    private final MembershipWriter membershipWriter;
    private final CloudinaryClient cloudinaryClient;
    private final ClubEventPublisher eventPublisher;
    private final ClubLifecycle clubLifecycle;
    private final CloudinaryProperties cloudinaryProperties;
    private final Clock clock;
    private final ClubRequestRepository requestRepository;
    private final ClubStatisticsRepository statisticsRepository;

    // CLB riêng tư vẫn hiện trong tìm kiếm để bộ lọc công khai/riêng tư có ý nghĩa; chỉ CLB ACTIVE
    @Override
    @Transactional(readOnly = true)
    public PageResponse<ClubSummaryResponse> search(String keyword, ClubVisibility visibility, Boolean joined,
                                                    Integer minMembers,
                                                    Integer maxMembers, String sortBy, String direction,
                                                    int page, int size) {
        if (minMembers != null && maxMembers != null && minMembers > maxMembers) {
            throw new AppException(ClubErrorCode.INVALID_MEMBER_RANGE);
        }
        String me = SecurityUtils.getCurrentUserId();
        Specification<Club> spec = Specification.where(ClubSpecifications.clubStatus(ClubStatus.ACTIVE))
                .and(ClubSpecifications.visibility(visibility))
                .and(ClubSpecifications.membership(me, joined))
                .and(ClubSpecifications.minMembers(minMembers))
                .and(ClubSpecifications.maxMembers(maxMembers))
                .and(ClubSpecifications.clubKeyword(keyword));
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        String field = SORT_FIELDS.getOrDefault(sortBy == null ? "memberCount" : sortBy, "memberCount");
        // id làm tiêu chí phụ để thứ tự ổn định giữa các trang khi nhiều CLB bằng nhau
        Sort sort = Sort.by(new Sort.Order(dir, field), Sort.Order.asc("id"));
        Page<Club> clubs = clubRepository.findAll(spec, PageRequest.of(page, size, sort));
        Map<String, ClubSummaryResponse> summaries = viewAssembler.summaries(clubs.getContent(), me);
        return PageResponse.from(clubs.map(c -> summaries.get(c.getId())));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ClubSummaryResponse> getMyClubs(ClubRole role, String keyword, int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        PageRequest pageable = PageRequest.of(page, size);
        // Từ khóa lọc ngay trong SQL (tên hoặc mã CLB) để phân trang đúng, không lọc trên trang đã tải ở app
        String pattern = TextUtils.trimToNull(keyword) == null ? null : TextUtils.likePattern(keyword);
        Page<ClubMember> memberships;
        if (pattern == null) {
            memberships = role == null
                    ? memberRepository.findMyMemberships(me, pageable)
                    : memberRepository.findMyMembershipsWithRole(me, role, pageable);
        } else {
            memberships = role == null
                    ? memberRepository.findMyMembershipsMatching(me, pattern, pageable)
                    : memberRepository.findMyMembershipsWithRoleMatching(me, role, pattern, pageable);
        }
        Map<String, Club> clubs = new HashMap<>();
        clubRepository.findAllById(memberships.getContent().stream().map(ClubMember::getClubId).toList())
                .forEach(c -> clubs.put(c.getId(), c));
        Map<String, ClubSummaryResponse> summaries = viewAssembler.summaries(List.copyOf(clubs.values()), me);
        return PageResponse.from(memberships.map(m -> summaries.get(m.getClubId())));
    }

    // Thông tin công khai: người ngoài cũng xem được; CLB tạm khóa chỉ thành viên xem được
    @Override
    @Transactional(readOnly = true)
    public ClubDetailResponse getClub(String clubId) {
        String me = SecurityUtils.getCurrentUserId();
        Club club = clubRepository.findById(clubId)
                .filter(c -> !c.isDeleted())
                .orElseThrow(() -> new AppException(ClubErrorCode.CLUB_NOT_FOUND));
        if (club.getStatus() == ClubStatus.SUSPENDED && permissionService.findMembership(clubId, me).isEmpty()) {
            throw new AppException(ClubErrorCode.CLUB_SUSPENDED);
        }
        return viewAssembler.detail(club, me);
    }

    @Override
    @Transactional(readOnly = true)
    public UserClubStatsResponse getUserStats(String userId) {
        return new UserClubStatsResponse(memberRepository.countActiveMemberships(userId),
                memberRepository.countActiveLedClubs(userId));
    }

    @Override
    @Transactional
    public ClubDetailResponse update(String clubId, UpdateClubRequest request) {
        if (request.hasNoChanges()) {
            throw new AppException(ClubErrorCode.NOTHING_TO_UPDATE);
        }
        String me = SecurityUtils.getCurrentUserId();
        permissionService.require(clubId, me, ClubPermission.CLUB_UPDATE);
        Club club = permissionService.requireActiveClub(clubId);

        if (request.getName() != null) {
            String name = TextUtils.normalizeName(request.getName());
            // Chỉ đổi hoa thường của chính tên mình thì không phải kiểm tra trùng
            if (!TextUtils.nameKey(name).equals(TextUtils.nameKey(club.getName()))
                    && clubRepository.existsAliveWithName(TextUtils.nameKey(name), clubId)) {
                throw new AppException(ClubErrorCode.CLUB_NAME_TAKEN);
            }
            club.setName(name);
        }
        if (request.getDescription() != null) {
            club.setDescription(request.getDescription().trim());
        }
        applyAvatar(club, request);
        boolean becamePublic = request.getVisibility() == ClubVisibility.PUBLIC
                && club.getVisibility() == ClubVisibility.PRIVATE;
        if (request.getVisibility() != null) {
            club.setVisibility(request.getVisibility());
        }
        try {
            clubRepository.flush();
        } catch (DataIntegrityViolationException e) {
            // CLB khác vừa đổi sang cùng tên: ux_clubs_alive_name chặn
            throw new AppException(ClubErrorCode.CLUB_NAME_TAKEN);
        }
        if (becamePublic) {
            approvePendingJoinRequests(club, me);
        }
        return viewAssembler.detail(club, me);
    }

    @Override
    @Transactional(readOnly = true)
    public UploadSignatureResponse createAvatarSignature(String clubId) {
        permissionService.require(clubId, SecurityUtils.getCurrentUserId(), ClubPermission.CLUB_UPDATE);
        return cloudinaryClient.sign(avatarFolder(clubId));
    }

    /**
     * Xóa mềm: giữ dòng thành viên để lịch sử sự kiện còn hiển thị, mọi truy vấn chỉ lấy CLB chưa xóa.
     * Bắt nhập lại tên vì không hoàn tác được.
     */
    @Override
    @Transactional
    public void delete(String clubId, DeleteClubRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        permissionService.require(clubId, me, ClubPermission.CLUB_DELETE);
        Club club = permissionService.requireActiveClub(clubId);
        String confirm = TextUtils.normalizeName(request.getConfirmName());
        if (confirm == null || !TextUtils.nameKey(confirm).equals(TextUtils.nameKey(club.getName()))) {
            throw new FieldValidationException("confirmName", "club.validation.confirm_name_mismatch");
        }
        clubLifecycle.deleteClub(club, me, null, TimeUtils.now(clock));
    }

    // null = không đổi; cả hai rỗng = xóa avatar; ảnh cũ xóa trên Cloudinary sau commit
    private void applyAvatar(Club club, UpdateClubRequest request) {
        if (request.getAvatarPublicId() == null) {
            return;
        }
        String oldPublicId = club.getAvatarPublicId();
        String newPublicId = TextUtils.trimToNull(request.getAvatarPublicId());
        if (newPublicId == null) {
            club.setAvatarPublicId(null);
            club.setAvatarUrl(null);
        } else {
            String newUrl = request.getAvatarUrl().trim();
            cloudinaryClient.validateImage(newUrl, newPublicId, avatarFolder(club.getId()));
            club.setAvatarPublicId(newPublicId);
            club.setAvatarUrl(newUrl);
        }
        if (oldPublicId != null && !oldPublicId.equals(newPublicId)) {
            cloudinaryClient.deleteImageAfterCommit(oldPublicId);
        }
    }

    /**
     * Chuyển riêng tư -> công khai: ai đang chờ duyệt thì được vào luôn (công khai là ai cũng vào được),
     * lần lượt từ người chờ lâu nhất cho tới khi CLB đầy. Người không đủ điều kiện thì yêu cầu giữ nguyên.
     */
    private void approvePendingJoinRequests(Club club, String leaderId) {
        LocalDateTime now = TimeUtils.now(clock);
        for (ClubJoinRequest request : joinRequestRepository.findByClubIdAndStatusOrderByCreatedAtAscIdAsc(
                club.getId(), JoinRequestStatus.PENDING)) {
            if (!userCopyService.isAvailable(request.getUserId()) || !membershipWriter.canAdd(club, request.getUserId())) {
                continue;
            }
            membershipWriter.addMember(club, request.getUserId(), ClubRole.MEMBER, now);
            request.approve(leaderId, now);
            eventPublisher.notify(club, ClubNotificationType.JOIN_REQUEST_APPROVED, leaderId, List.of(request.getUserId()));
        }
    }

    private String avatarFolder(String clubId) {
        return cloudinaryProperties.getClubFolderPrefix() + "/" + clubId;
    }

    // ---------- Admin hệ thống: xem cả CLB đã xóa, tạm khóa, mở khóa, xóa, thống kê (trước đây AdminClubService) ----------

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminClubSummaryResponse> searchForAdmin(ClubStatus status, ClubVisibility visibility, String keyword,
                                                           Integer minMembers, Integer maxMembers, String sortBy,
                                                           String direction, int page, int size) {
        if (minMembers != null && maxMembers != null && minMembers > maxMembers) {
            throw new AppException(ClubErrorCode.INVALID_MEMBER_RANGE);
        }
        Specification<Club> spec = Specification.where(ClubSpecifications.adminStatus(status))
                .and(ClubSpecifications.visibility(visibility))
                .and(ClubSpecifications.minMembers(minMembers))
                .and(ClubSpecifications.maxMembers(maxMembers))
                .and(ClubSpecifications.clubKeyword(keyword));
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        String field = SORT_FIELDS.getOrDefault(sortBy == null ? "foundedAt" : sortBy, "foundedAt");
        Page<Club> clubs = clubRepository.findAll(spec, PageRequest.of(page, size,
                Sort.by(new Sort.Order(dir, field), Sort.Order.asc("id"))));
        Map<String, UserSummaryResponse> leaders = leadersOf(clubs.getContent());
        return PageResponse.from(clubs.map(c -> ClubMapper.toAdminSummary(c, leaders.get(c.getId()))));
    }

    // Admin thấy cả CLB đã xóa (khác API của người dùng)
    @Override
    @Transactional(readOnly = true)
    public AdminClubDetailResponse getForAdmin(String clubId) {
        return toDetail(load(clubId));
    }

    /**
     * Tạm khóa: mọi thao tác bên trong CLB bị chặn bởi ClubPermissionService.requireActiveClub (CLUB_SUSPENDED),
     * thông tin vẫn giữ nguyên để mở khóa lại được.
     */
    @Override
    @Transactional
    public AdminClubDetailResponse suspend(String clubId, String reason) {
        Club club = loadAlive(clubId);
        if (club.getStatus() != ClubStatus.ACTIVE) {
            throw new AppException(ClubErrorCode.CLUB_ALREADY_SUSPENDED);
        }
        club.setStatus(ClubStatus.SUSPENDED);
        club.setStatusReason(reason);
        eventPublisher.notify(club, ClubNotificationType.CLUB_SUSPENDED, SecurityUtils.getCurrentUserId(),
                memberRepository.findUserIdsByClubId(clubId), Map.of("reason", reason));
        return toDetail(club);
    }

    @Override
    @Transactional
    public AdminClubDetailResponse reactivate(String clubId) {
        Club club = loadAlive(clubId);
        if (club.getStatus() != ClubStatus.SUSPENDED) {
            throw new AppException(ClubErrorCode.CLUB_NOT_SUSPENDED);
        }
        club.setStatus(ClubStatus.ACTIVE);
        club.setStatusReason(null);
        eventPublisher.notify(club, ClubNotificationType.CLUB_REACTIVATED, SecurityUtils.getCurrentUserId(),
                memberRepository.findUserIdsByClubId(clubId));
        return toDetail(club);
    }

    // Cùng logic xóa của Leader (API 13) và hủy sự kiện của 6B; admin không phải thành viên nên Leader cũng nhận thông báo
    @Override
    @Transactional
    public void deleteByAdmin(String clubId, String reason) {
        Club club = loadAlive(clubId);
        clubLifecycle.deleteClub(club, SecurityUtils.getCurrentUserId(), reason, TimeUtils.now(clock));
    }

    @Override
    @Transactional(readOnly = true)
    public AdminClubStatisticsResponse getAdminStatistics() {
        LocalDateTime now = TimeUtils.now(clock);
        List<Club> topByMembers = clubRepository.findTop5ByStatusOrderByMemberCountDescIdAsc(ClubStatus.ACTIVE);
        List<Club> topByEvents = clubRepository.findTop5ByStatusOrderByPublishedEventCountDescIdAsc(ClubStatus.ACTIVE);
        Map<String, UserSummaryResponse> leaders = leadersOf(
                Stream.concat(topByMembers.stream(), topByEvents.stream()).distinct().toList());
        return AdminClubStatisticsResponse.builder()
                .clubsByStatus(StatsUtils.countsByKey(ClubStatus.values(), statisticsRepository.countClubsByStatus()))
                .clubsByVisibility(StatsUtils.countsByKey(ClubVisibility.values(),
                        statisticsRepository.countAliveClubsByVisibility()))
                .newClubsByMonth(StatsUtils.lastMonths(CLUB_MONTHS, now,
                        statisticsRepository.countClubsFoundedByMonth(StatsUtils.monthsAgoStart(CLUB_MONTHS, now))))
                .requestsByStatus(StatsUtils.countsByKey(ClubRequestStatus.values(), statisticsRepository.countRequestsByStatus()))
                .totalMemberships(statisticsRepository.countAliveMemberships())
                .eventsByStatus(StatsUtils.countsByKey(ClubEventStatus.values(), statisticsRepository.countEventsByStatus()))
                .eventsByType(StatsUtils.countsByKey(ClubEventType.values(), statisticsRepository.countEventsByType()))
                .totalEventParticipants(statisticsRepository.countEventParticipants())
                .totalEventDistanceMeters(statisticsRepository.sumAllEventDistance())
                .topClubsByMembers(topByMembers.stream().map(c -> ClubMapper.toAdminSummary(c, leaders.get(c.getId()))).toList())
                .topClubsByEvents(topByEvents.stream().map(c -> ClubMapper.toAdminSummary(c, leaders.get(c.getId()))).toList())
                .build();
    }

    private AdminClubDetailResponse toDetail(Club club) {
        String requesterId = requestRepository.findById(club.getSourceRequestId()).map(r -> r.getRequesterId()).orElse(null);
        UserSummaryResponse leader = leadersOf(List.of(club)).get(club.getId());
        PendingCount pending = statisticsRepository.countPending(club.getId());
        return ClubMapper.toAdminDetail(club, leader,
                StatsUtils.countsByKey(ClubRole.values(), statisticsRepository.countMembersByRole(club.getId())),
                pending.getJoinRequests().longValue(), pending.getEvents().longValue(),
                requesterId == null ? null : userCopyService.summary(requesterId));
    }

    // Leader của cả trang: một truy vấn thành viên + một lần summaries
    private Map<String, UserSummaryResponse> leadersOf(List<Club> clubs) {
        Map<String, UserSummaryResponse> result = new HashMap<>();
        if (clubs.isEmpty()) {
            return result;
        }
        List<ClubMember> leaders = memberRepository.findByClubIdInAndRole(clubs.stream().map(Club::getId).toList(), ClubRole.LEADER);
        Map<String, UserSummaryResponse> users = leaders.isEmpty() ? Map.of()
                : userCopyService.summaries(leaders.stream().map(ClubMember::getUserId).toList());
        leaders.forEach(m -> result.put(m.getClubId(), users.get(m.getUserId())));
        return result;
    }

    private Club load(String clubId) {
        return clubRepository.findById(clubId).orElseThrow(() -> new AppException(ClubErrorCode.CLUB_NOT_FOUND));
    }

    // Thao tác lên CLB đã xóa trả NOT_FOUND (không khóa / mở khóa / xóa lại được)
    private Club loadAlive(String clubId) {
        Club club = load(clubId);
        if (club.isDeleted()) {
            throw new AppException(ClubErrorCode.CLUB_NOT_FOUND);
        }
        return club;
    }
}
