package DoAn2026.ClubService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Configuration.ClubServiceProperties.CloudinaryProperties;
import DoAn2026.ClubService.Configuration.ClubServiceProperties.ClubProperties;
import DoAn2026.ClubService.Dto.Request.CreateClubRequestRequest;
import DoAn2026.ClubService.Dto.Response.AdminClubRequestResponse;
import DoAn2026.ClubService.Dto.Response.ClubRequestResponse;
import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Client.SocialClient;
import DoAn2026.ClubService.Entity.ClubInvitation;
import DoAn2026.ClubService.Entity.ClubMember;
import DoAn2026.ClubService.Entity.ClubRequest;
import DoAn2026.ClubService.Enums.ClubRequestStatus;
import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Enums.ClubStatus;
import DoAn2026.ClubService.Enums.InvitationStatus;
import DoAn2026.ClubService.Event.ClubEventPublisher;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.ClubService.Mapper.ClubMapper;
import DoAn2026.ClubService.Repository.ClubInvitationRepository;
import DoAn2026.ClubService.Repository.ClubMemberRepository.UserCount;
import DoAn2026.ClubService.Repository.ClubMemberRepository;
import DoAn2026.ClubService.Repository.ClubRepository;
import DoAn2026.ClubService.Repository.ClubRequestRepository;
import DoAn2026.ClubService.Repository.ClubSpecifications;
import DoAn2026.ClubService.Service.ClubRequestService;
import DoAn2026.ClubService.Service.ClubUserCopyService;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UploadSignatureResponse;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Media.CloudinaryClient;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.Ids;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Yêu cầu tạo CLB: người dùng gửi, xem, hủy; admin duyệt / từ chối. Gộp ClubRequestServiceImpl và
 * AdminClubRequestServiceImpl.
 */
@Service
@RequiredArgsConstructor
public class ClubRequestServiceImpl implements ClubRequestService {

    private final ClubRequestRepository requestRepository;
    private final ClubRepository clubRepository;
    private final ClubMemberRepository memberRepository;
    private final ClubUserCopyService userCopyService;
    private final CloudinaryClient cloudinaryClient;
    private final ClubEventPublisher eventPublisher;
    private final CloudinaryProperties cloudinaryProperties;
    private final ClubProperties clubProperties;
    private static final Sort OLDEST_FIRST = Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"));
    private final Clock clock;
    private final SocialClient socialClient;
    private final ClubInvitationRepository invitationRepository;

    @Override
    @Transactional
    public ClubRequestResponse create(CreateClubRequestRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        userCopyService.requireAvailable(me);
        int maxPending = clubProperties.getMaxPendingRequestsPerUser();
        if (requestRepository.countByRequesterIdAndStatus(me, ClubRequestStatus.PENDING) >= maxPending) {
            throw new AppException(ClubErrorCode.TOO_MANY_PENDING_REQUESTS, maxPending);
        }
        // Được duyệt thì thành Leader: chặn từ lúc gửi để không phải từ chối sau
        int maxLed = clubProperties.getMaxLedClubsPerUser();
        if (memberRepository.countAliveLedClubs(me) >= maxLed) {
            throw new AppException(ClubErrorCode.LED_CLUB_LIMIT_EXCEEDED, maxLed);
        }
        String name = TextUtils.normalizeName(request.getName());
        String nameKey = TextUtils.nameKey(name);
        if (clubRepository.existsAliveWithName(nameKey) || requestRepository.existsPendingWithName(nameKey)) {
            throw new AppException(ClubErrorCode.CLUB_NAME_TAKEN);
        }
        String avatarPublicId = TextUtils.trimToNull(request.getAvatarPublicId());
        String avatarUrl = TextUtils.trimToNull(request.getAvatarUrl());
        if (avatarPublicId != null) {
            cloudinaryClient.validateImage(avatarUrl, avatarPublicId, avatarFolder(me));
        }
        List<String> collaborators = validCollaborators(me, request.getCollaboratorIds());

        ClubRequest saved;
        try {
            saved = requestRepository.saveAndFlush(ClubRequest.builder()
                    .requesterId(me)
                    .name(name)
                    .description(request.getDescription().trim())
                    .visibility(request.getVisibility())
                    .avatarPublicId(avatarPublicId)
                    .avatarUrl(avatarUrl)
                    .collaboratorIds(collaborators.isEmpty() ? null : String.join(",", collaborators))
                    .status(ClubRequestStatus.PENDING)
                    .build());
        } catch (DataIntegrityViolationException e) {
            // Hai người gửi cùng tên cùng lúc: ux_club_requests_pending_name chặn người sau
            throw new AppException(ClubErrorCode.CLUB_NAME_TAKEN);
        }
        eventPublisher.publishRequestSubmitted(saved);
        return ClubMapper.toRequest(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ClubRequestResponse> getMyRequests(ClubRequestStatus status, int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        PageRequest pageable = PageRequest.of(page, size);
        Page<ClubRequest> requests = status == null
                ? requestRepository.findByRequesterIdOrderByCreatedAtDesc(me, pageable)
                : requestRepository.findByRequesterIdAndStatusOrderByCreatedAtDesc(me, status, pageable);
        return PageResponse.from(requests.map(ClubMapper::toRequest));
    }

    // Của người khác cũng trả NOT_FOUND: không lộ id yêu cầu có tồn tại hay không
    @Override
    @Transactional
    public ClubRequestResponse cancel(String requestId) {
        String me = SecurityUtils.getCurrentUserId();
        ClubRequest request = requestRepository.findById(requestId)
                .filter(r -> r.getRequesterId().equals(me))
                .orElseThrow(() -> new AppException(ClubErrorCode.CLUB_REQUEST_NOT_FOUND));
        request.cancel();
        return ClubMapper.toRequest(request);
    }

    // Mỗi người một thư mục: ảnh của yêu cầu chỉ chấp nhận trong thư mục của chính người gửi
    @Override
    public UploadSignatureResponse createAvatarSignature() {
        return cloudinaryClient.sign(avatarFolder(SecurityUtils.getCurrentUserId()));
    }

    private String avatarFolder(String userId) {
        return cloudinaryProperties.getClubRequestFolderPrefix() + "/" + userId;
    }

    // ---------- Admin duyệt hoặc từ chối yêu cầu tạo CLB (trước đây AdminClubRequestService) ----------

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminClubRequestResponse> getRequests(ClubRequestStatus status, String keyword, int page, int size) {
        Specification<ClubRequest> spec = Specification
                .where(ClubSpecifications.requestStatus(status == null ? ClubRequestStatus.PENDING : status))
                .and(ClubSpecifications.requestKeyword(keyword));
        Page<ClubRequest> requests = requestRepository.findAll(spec, PageRequest.of(page, size, OLDEST_FIRST));
        return PageResponse.from(requests.map(toResponses(requests.getContent())::get));
    }

    @Override
    @Transactional(readOnly = true)
    public AdminClubRequestResponse getRequest(String requestId) {
        ClubRequest request = load(requestId);
        return toResponses(List.of(request)).get(request);
    }

    /**
     * Một transaction: tạo CLB, Leader, đánh dấu yêu cầu đã duyệt. Kiểm tra lại người gửi và giới hạn Leader
     * vì có thể đã thay đổi từ lúc gửi (bị khóa, được duyệt CLB khác).
     */
    @Override
    @Transactional
    public AdminClubRequestResponse approve(String requestId) {
        String adminId = SecurityUtils.getCurrentUserId();
        ClubRequest request = load(requestId);
        if (!request.isPending()) {
            throw new AppException(ClubErrorCode.CLUB_REQUEST_NOT_PENDING);
        }
        userCopyService.requireAvailable(request.getRequesterId());
        int maxLed = clubProperties.getMaxLedClubsPerUser();
        if (memberRepository.countAliveLedClubs(request.getRequesterId()) >= maxLed) {
            throw new AppException(ClubErrorCode.LED_CLUB_LIMIT_EXCEEDED, maxLed);
        }
        if (clubRepository.existsAliveWithName(TextUtils.nameKey(request.getName()))) {
            throw new AppException(ClubErrorCode.CLUB_NAME_TAKEN);
        }

        LocalDateTime now = TimeUtils.now(clock);
        Club club;
        try {
            club = clubRepository.saveAndFlush(Club.builder()
                    .clubCode(clubRepository.nextClubCode())
                    .name(request.getName())
                    .description(request.getDescription())
                    .visibility(request.getVisibility())
                    // Avatar để nguyên ở thư mục club-requests, không cần chép sang thư mục clubs
                    .avatarUrl(request.getAvatarUrl())
                    .avatarPublicId(request.getAvatarPublicId())
                    .status(ClubStatus.ACTIVE)
                    .memberCount(1)
                    .publishedEventCount(0)
                    .sourceRequestId(request.getId())
                    .foundedAt(now)
                    .build());
        } catch (DataIntegrityViolationException e) {
            // Một CLB khác vừa được tạo cùng tên: ux_clubs_alive_name chặn
            throw new AppException(ClubErrorCode.CLUB_NAME_TAKEN);
        }
        memberRepository.save(ClubMember.builder()
                .clubId(club.getId())
                .userId(request.getRequesterId())
                .role(ClubRole.LEADER)
                .joinedAt(now)
                .roleChangedAt(now)
                .build());
        request.approve(adminId, club.getId(), now);
        eventPublisher.publishRequestReviewed(request);
        inviteCollaborators(club, request, now);
        return toResponses(List.of(request)).get(request);
    }

    /**
     * Cộng tác viên lúc gửi: không trùng, không phải mình, tối đa 5, phải là bạn bè (kiểm tra bên Social).
     * Trả danh sách đã chuẩn hóa (giữ thứ tự chọn).
     */
    private List<String> validCollaborators(String me, List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<String> unique = new java.util.ArrayList<>(new LinkedHashSet<>(ids));
        if (unique.size() != ids.size() || unique.size() > 5 || unique.contains(me)) {
            throw new AppException(ClubErrorCode.INVALID_COLLABORATORS);
        }
        for (String id : unique) {
            userCopyService.requireAvailable(id);
            if (!socialClient.areFriends(me, id)) {
                throw new AppException(ClubErrorCode.INVALID_COLLABORATORS);
            }
        }
        return unique;
    }

    /**
     * CLB vừa được duyệt: gửi lời mời vai trò COLLABORATOR cho từng người đã chọn (người mời = người tạo). Người không
     * còn dùng được (bị khóa, đã xóa) thì bỏ qua, không làm hỏng việc duyệt.
     */
    private void inviteCollaborators(Club club, ClubRequest request, LocalDateTime now) {
        for (String inviteeId : request.collaboratorIdList()) {
            if (inviteeId.equals(request.getRequesterId()) || !userCopyService.isAvailable(inviteeId)) {
                continue;
            }
            ClubInvitation invitation = invitationRepository.save(ClubInvitation.builder()
                    .clubId(club.getId())
                    .inviterId(request.getRequesterId())
                    .inviteeId(inviteeId)
                    .role(ClubRole.COLLABORATOR)
                    .status(InvitationStatus.PENDING)
                    .createdAt(now)
                    .expiresAt(now.plus(clubProperties.getInvitationTtl()))
                    .build());
            eventPublisher.publishMemberInvited(club, invitation);
        }
    }

    @Override
    @Transactional
    public AdminClubRequestResponse reject(String requestId, String reason) {
        String adminId = SecurityUtils.getCurrentUserId();
        ClubRequest request = load(requestId);
        request.reject(adminId, reason.trim(), TimeUtils.now(clock));
        eventPublisher.publishRequestReviewed(request);
        return toResponses(List.of(request)).get(request);
    }

    private ClubRequest load(String requestId) {
        return requestRepository.findById(requestId)
                .orElseThrow(() -> new AppException(ClubErrorCode.CLUB_REQUEST_NOT_FOUND));
    }

    // Người gửi, người duyệt và số CLB đang làm Leader của cả trang: hai truy vấn IN
    private Map<ClubRequest, AdminClubRequestResponse> toResponses(List<ClubRequest> requests) {
        Set<String> userIds = new LinkedHashSet<>();
        Set<String> requesterIds = new LinkedHashSet<>();
        for (ClubRequest request : requests) {
            userIds.add(request.getRequesterId());
            requesterIds.add(request.getRequesterId());
            if (request.getReviewedBy() != null) {
                userIds.add(request.getReviewedBy());
            }
        }
        Map<String, UserSummaryResponse> users = userIds.isEmpty() ? Map.of() : userCopyService.summaries(userIds);
        Map<String, Long> ledCounts = new HashMap<>();
        if (!requesterIds.isEmpty()) {
            for (UserCount row : memberRepository.countAliveLedClubsByUsers(requesterIds)) {
                ledCounts.put(row.getUserId(), row.getTotal());
            }
        }
        Map<ClubRequest, AdminClubRequestResponse> result = new HashMap<>();
        for (ClubRequest request : requests) {
            result.put(request, ClubMapper.toAdminRequest(request, users,
                    ledCounts.getOrDefault(request.getRequesterId(), 0L).intValue()));
        }
        return result;
    }
}
