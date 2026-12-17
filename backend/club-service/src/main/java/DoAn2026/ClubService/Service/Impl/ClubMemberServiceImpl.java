package DoAn2026.ClubService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Configuration.ClubServiceProperties.ClubProperties;
import DoAn2026.ClubService.Dto.Request.ChangeRoleRequest;
import DoAn2026.ClubService.Dto.Request.JoinClubRequest;
import DoAn2026.ClubService.Dto.Request.TransferLeadershipRequest;
import DoAn2026.ClubService.Dto.Response.ClubDetailResponse;
import DoAn2026.ClubService.Dto.Response.ClubMemberResponse;
import DoAn2026.ClubService.Dto.Response.JoinClubResponse;
import DoAn2026.ClubService.Dto.Response.JoinRequestResponse;
import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubInvitation;
import DoAn2026.ClubService.Entity.ClubJoinRequest;
import DoAn2026.ClubService.Entity.ClubMember;
import DoAn2026.ClubService.Enums.ClubNotificationType;
import DoAn2026.ClubService.Enums.ClubPermission;
import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Enums.ClubVisibility;
import DoAn2026.ClubService.Enums.InvitationStatus;
import DoAn2026.ClubService.Enums.JoinRequestStatus;
import DoAn2026.ClubService.Enums.MembershipStatus;
import DoAn2026.ClubService.Event.ClubEventPublisher;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.ClubService.Mapper.ClubMapper;
import DoAn2026.ClubService.Repository.ClubInvitationRepository;
import DoAn2026.ClubService.Repository.ClubJoinRequestRepository;
import DoAn2026.ClubService.Repository.ClubMemberRepository;
import DoAn2026.ClubService.Service.ClubMemberService;
import DoAn2026.ClubService.Service.ClubPermissionService;
import DoAn2026.ClubService.Service.ClubUserCopyService;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.TextUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Vào / ra CLB: tham gia, rời, thành viên, đổi vai trò, chuyển Leader và yêu cầu tham gia CLB riêng tư.
 * Gộp ClubMemberServiceImpl và ClubJoinRequestServiceImpl; MembershipWriter là lớp phụ trợ package-private.
 */
@Service
@RequiredArgsConstructor
public class ClubMemberServiceImpl implements ClubMemberService {

    private final ClubMemberRepository memberRepository;
    private final ClubJoinRequestRepository joinRequestRepository;
    private final ClubInvitationRepository invitationRepository;
    private final ClubPermissionService permissionService;
    private final ClubUserCopyService userCopyService;
    private final MembershipWriter membershipWriter;
    private final ClubViewAssembler viewAssembler;
    private final ClubEventPublisher eventPublisher;
    private final ClubProperties clubProperties;
    private final Clock clock;

    @Override
    @Transactional
    public JoinClubResponse join(String clubId, JoinClubRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        Club club = permissionService.requireActiveClub(clubId);
        if (permissionService.findMembership(clubId, me).isPresent()) {
            throw new AppException(ClubErrorCode.ALREADY_CLUB_MEMBER);
        }
        userCopyService.requireAvailable(me);
        LocalDateTime now = TimeUtils.now(clock);

        // Đã được mời mà bấm "Tham gia": coi như chấp nhận lời mời, kể cả CLB riêng tư
        ClubInvitation invitation = invitationRepository
                .findByClubIdAndInviteeIdAndStatus(clubId, me, InvitationStatus.PENDING)
                .filter(i -> !i.isExpired(now))
                .orElse(null);
        if (invitation != null) {
            return joined(membershipWriter.acceptInvitation(invitation, club, now));
        }
        if (club.getVisibility() == ClubVisibility.PUBLIC) {
            return joined(membershipWriter.addMember(club, me, ClubRole.MEMBER, now));
        }

        if (joinRequestRepository.existsByClubIdAndUserIdAndStatus(clubId, me, JoinRequestStatus.PENDING)) {
            throw new AppException(ClubErrorCode.JOIN_REQUEST_ALREADY_PENDING);
        }
        ClubJoinRequest joinRequest;
        try {
            joinRequest = joinRequestRepository.saveAndFlush(ClubJoinRequest.builder()
                    .clubId(clubId)
                    .userId(me)
                    .message(TextUtils.trimToNull(request == null ? null : request.getMessage()))
                    .status(JoinRequestStatus.PENDING)
                    .createdAt(now)
                    .build());
        } catch (DataIntegrityViolationException e) {
            // Bấm hai lần cùng lúc: ux_join_requests_pending chặn lần thứ hai
            throw new AppException(ClubErrorCode.JOIN_REQUEST_ALREADY_PENDING);
        }
        List<String> reviewers = memberRepository.findUserIdsByClubIdAndRoleIn(clubId,
                ClubRole.rolesWith(ClubPermission.JOIN_REQUEST_REVIEW));
        eventPublisher.notify(club, ClubNotificationType.JOIN_REQUEST_SUBMITTED, me, reviewers);
        return JoinClubResponse.builder()
                .status(MembershipStatus.JOIN_REQUESTED)
                .joinRequestId(joinRequest.getId())
                .build();
    }

    // Leader phải chuyển quyền trước: CLB luôn có đúng một Leader
    @Override
    @Transactional
    public void leave(String clubId) {
        String me = SecurityUtils.getCurrentUserId();
        ClubMember member = permissionService.requireMember(clubId, me);
        if (member.isLeader()) {
            throw new AppException(ClubErrorCode.LEADER_CANNOT_LEAVE);
        }
        membershipWriter.removeMember(permissionService.requireActiveClub(clubId), member);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ClubMemberResponse> getMembers(String clubId, ClubRole role, String keyword, int page, int size) {
        permissionService.require(clubId, SecurityUtils.getCurrentUserId(), ClubPermission.CLUB_VIEW);
        String pattern = TextUtils.likePattern(keyword);
        PageRequest pageable = PageRequest.of(page, size);
        Page<ClubMember> members = role == null
                ? memberRepository.findMembers(clubId, pattern, pageable)
                : memberRepository.findMembersWithRole(clubId, role, pattern, pageable);
        Map<String, UserSummaryResponse> users = members.isEmpty() ? Map.of()
                : userCopyService.summaries(members.getContent().stream().map(ClubMember::getUserId).toList());
        return PageResponse.from(members.map(m -> ClubMapper.toMember(m, users)));
    }

    @Override
    @Transactional
    public void removeMember(String clubId, String userId) {
        String me = SecurityUtils.getCurrentUserId();
        ClubMember actor = permissionService.require(clubId, me, ClubPermission.MEMBER_REMOVE);
        if (me.equals(userId)) {
            throw new AppException(ClubErrorCode.CANNOT_TARGET_SELF);
        }
        ClubMember target = memberRepository.findByClubIdAndUserId(clubId, userId)
                .orElseThrow(() -> new AppException(ClubErrorCode.MEMBER_NOT_FOUND));
        permissionService.requireCanManage(actor, target);
        Club club = permissionService.requireActiveClub(clubId);
        membershipWriter.removeMember(club, target);
        eventPublisher.notify(club, ClubNotificationType.MEMBER_REMOVED, me, List.of(userId));
    }

    // Chỉ cấp/thu hồi Collaborator; đổi Leader phải qua transferLeadership để luôn có đúng một Leader
    @Override
    @Transactional
    public ClubMemberResponse changeRole(String clubId, String userId, ChangeRoleRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        permissionService.require(clubId, me, ClubPermission.MEMBER_CHANGE_ROLE);
        if (request.getRole() == ClubRole.LEADER) {
            throw new AppException(ClubErrorCode.INVALID_ROLE_CHANGE);
        }
        if (me.equals(userId)) {
            throw new AppException(ClubErrorCode.CANNOT_TARGET_SELF);
        }
        ClubMember target = memberRepository.findByClubIdAndUserId(clubId, userId)
                .orElseThrow(() -> new AppException(ClubErrorCode.MEMBER_NOT_FOUND));
        if (target.getRole() != request.getRole()) {
            target.changeRole(request.getRole(), TimeUtils.now(clock));
            Club club = permissionService.requireActiveClub(clubId);
            eventPublisher.notify(club, ClubNotificationType.ROLE_CHANGED, me, List.of(userId),
                    Map.of("role", request.getRole().name()));
        }
        return ClubMapper.toMember(target, userCopyService.summaries(List.of(userId)));
    }

    /**
     * Hạ mình xuống Collaborator và flush trước, rồi mới nâng người nhận: ux_club_members_one_leader được kiểm tra
     * sau mỗi câu lệnh, nâng trước thì CLB có hai Leader trong một khoảnh khắc và bị database từ chối.
     */
    @Override
    @Transactional
    public ClubDetailResponse transferLeadership(String clubId, TransferLeadershipRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        ClubMember leader = permissionService.require(clubId, me, ClubPermission.LEADERSHIP_TRANSFER);
        String newLeaderId = request.getNewLeaderId();
        if (me.equals(newLeaderId)) {
            throw new AppException(ClubErrorCode.CANNOT_TARGET_SELF);
        }
        ClubMember target = memberRepository.findByClubIdAndUserId(clubId, newLeaderId)
                .orElseThrow(() -> new AppException(ClubErrorCode.MEMBER_NOT_FOUND));
        userCopyService.requireAvailable(newLeaderId);
        int maxLed = clubProperties.getMaxLedClubsPerUser();
        if (memberRepository.countAliveLedClubs(newLeaderId) >= maxLed) {
            throw new AppException(ClubErrorCode.LED_CLUB_LIMIT_EXCEEDED, maxLed);
        }

        LocalDateTime now = TimeUtils.now(clock);
        leader.changeRole(ClubRole.COLLABORATOR, now);
        memberRepository.flush();
        target.changeRole(ClubRole.LEADER, now);
        memberRepository.flush();

        Club club = permissionService.requireActiveClub(clubId);
        eventPublisher.notify(club, ClubNotificationType.LEADERSHIP_TRANSFERRED, me,
                memberRepository.findUserIdsByClubId(clubId),
                Map.of("newLeaderName", userCopyService.displayNameOf(newLeaderId)));
        return viewAssembler.detail(club, me);
    }

    private JoinClubResponse joined(ClubMember member) {
        return JoinClubResponse.builder()
                .status(MembershipStatus.MEMBER)
                .member(ClubMapper.toMember(member, userCopyService.summaries(List.of(member.getUserId()))))
                .build();
    }

    // ---------- Yêu cầu tham gia CLB riêng tư (trước đây ClubJoinRequestService) ----------

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JoinRequestResponse> getJoinRequests(String clubId, JoinRequestStatus status, int page, int size) {
        permissionService.require(clubId, SecurityUtils.getCurrentUserId(), ClubPermission.JOIN_REQUEST_REVIEW);
        Page<ClubJoinRequest> requests = joinRequestRepository.findByClubIdAndStatusOrderByCreatedAtAscIdAsc(
                clubId, status == null ? JoinRequestStatus.PENDING : status, PageRequest.of(page, size));
        Map<String, UserSummaryResponse> users = usersOf(requests.getContent());
        return PageResponse.from(requests.map(r -> ClubMapper.toJoinRequest(r, users)));
    }

    @Override
    @Transactional
    public JoinRequestResponse approveJoinRequest(String clubId, Long requestId) {
        String me = SecurityUtils.getCurrentUserId();
        permissionService.require(clubId, me, ClubPermission.JOIN_REQUEST_REVIEW);
        Club club = permissionService.requireActiveClub(clubId);
        ClubJoinRequest request = loadPending(clubId, requestId);
        userCopyService.requireAvailable(request.getUserId());
        LocalDateTime now = TimeUtils.now(clock);
        membershipWriter.addMember(club, request.getUserId(), ClubRole.MEMBER, now);
        request.approve(me, now);
        eventPublisher.notify(club, ClubNotificationType.JOIN_REQUEST_APPROVED, me, List.of(request.getUserId()));
        return toResponse(request);
    }

    @Override
    @Transactional
    public JoinRequestResponse rejectJoinRequest(String clubId, Long requestId) {
        String me = SecurityUtils.getCurrentUserId();
        permissionService.require(clubId, me, ClubPermission.JOIN_REQUEST_REVIEW);
        Club club = permissionService.requireActiveClub(clubId);
        ClubJoinRequest request = loadPending(clubId, requestId);
        request.reject(me, TimeUtils.now(clock));
        eventPublisher.notify(club, ClubNotificationType.JOIN_REQUEST_REJECTED, me, List.of(request.getUserId()));
        return toResponse(request);
    }

    @Override
    @Transactional
    public JoinRequestResponse cancelMyJoinRequest(String clubId) {
        String me = SecurityUtils.getCurrentUserId();
        ClubJoinRequest request = joinRequestRepository.findByClubIdAndUserIdAndStatus(clubId, me, JoinRequestStatus.PENDING)
                .orElseThrow(() -> new AppException(ClubErrorCode.JOIN_REQUEST_NOT_FOUND));
        request.cancel();
        return toResponse(request);
    }

    // Yêu cầu của CLB khác hoặc đã xử lý đều trả NOT_FOUND: không còn gì để duyệt
    private ClubJoinRequest loadPending(String clubId, Long requestId) {
        return joinRequestRepository.findByIdAndClubId(requestId, clubId)
                .filter(ClubJoinRequest::isPending)
                .orElseThrow(() -> new AppException(ClubErrorCode.JOIN_REQUEST_NOT_FOUND));
    }

    private JoinRequestResponse toResponse(ClubJoinRequest request) {
        return ClubMapper.toJoinRequest(request, usersOf(List.of(request)));
    }

    // Người gửi và người duyệt của cả trang: một truy vấn IN
    private Map<String, UserSummaryResponse> usersOf(List<ClubJoinRequest> requests) {
        Set<String> ids = new LinkedHashSet<>();
        for (ClubJoinRequest request : requests) {
            ids.add(request.getUserId());
            if (request.getReviewedBy() != null) {
                ids.add(request.getReviewedBy());
            }
        }
        return ids.isEmpty() ? Map.of() : userCopyService.summaries(ids);
    }
}
