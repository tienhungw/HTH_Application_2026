package DoAn2026.ClubService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Client.SocialClient;
import DoAn2026.ClubService.Configuration.ClubServiceProperties.ClubProperties;
import DoAn2026.ClubService.Dto.Request.InviteMemberRequest;
import DoAn2026.ClubService.Dto.Response.ClubMemberResponse;
import DoAn2026.ClubService.Dto.Response.ClubSummaryResponse;
import DoAn2026.ClubService.Dto.Response.InvitationResponse;
import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubInvitation;
import DoAn2026.ClubService.Entity.ClubMember;
import DoAn2026.ClubService.Enums.ClubPermission;
import DoAn2026.ClubService.Enums.InvitationStatus;
import DoAn2026.ClubService.Event.ClubEventPublisher;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.ClubService.Mapper.ClubMapper;
import DoAn2026.ClubService.Repository.ClubInvitationRepository;
import DoAn2026.ClubService.Repository.ClubMemberRepository;
import DoAn2026.ClubService.Repository.ClubRepository;
import DoAn2026.ClubService.Repository.ClubSpecifications;
import DoAn2026.ClubService.Service.ClubInvitationService;
import DoAn2026.ClubService.Service.ClubPermissionService;
import DoAn2026.ClubService.Service.ClubUserCopyService;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.Ids;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class ClubInvitationServiceImpl implements ClubInvitationService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"));

    private final ClubInvitationRepository invitationRepository;
    private final ClubMemberRepository memberRepository;
    private final ClubRepository clubRepository;
    private final ClubPermissionService permissionService;
    private final ClubUserCopyService userCopyService;
    private final SocialClient socialClient;
    private final MembershipWriter membershipWriter;
    private final ClubViewAssembler viewAssembler;
    private final ClubEventPublisher eventPublisher;
    private final ClubProperties clubProperties;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public ClubInvitationServiceImpl(ClubInvitationRepository invitationRepository,
                                     ClubMemberRepository memberRepository,
                                     ClubRepository clubRepository,
                                     ClubPermissionService permissionService,
                                     ClubUserCopyService userCopyService,
                                     SocialClient socialClient,
                                     MembershipWriter membershipWriter,
                                     ClubViewAssembler viewAssembler,
                                     ClubEventPublisher eventPublisher,
                                     ClubProperties clubProperties,
                                     Clock clock,
                                     PlatformTransactionManager transactionManager) {
        this.invitationRepository = invitationRepository;
        this.memberRepository = memberRepository;
        this.clubRepository = clubRepository;
        this.permissionService = permissionService;
        this.userCopyService = userCopyService;
        this.socialClient = socialClient;
        this.membershipWriter = membershipWriter;
        this.viewAssembler = viewAssembler;
        this.eventPublisher = eventPublisher;
        this.clubProperties = clubProperties;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /**
     * Kiểm tra quan hệ bạn bè bên Social TRƯỚC khi mở transaction (không giữ kết nối database khi chờ HTTP),
     * rồi kiểm tra lại trạng thái trong transaction ngắn vì có thể đã đổi trong lúc chờ.
     */
    @Override
    public InvitationResponse invite(String clubId, InviteMemberRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        String inviteeId = request.getInviteeId();
        permissionService.require(clubId, me, ClubPermission.MEMBER_INVITE);
        if (me.equals(inviteeId)) {
            throw new AppException(ClubErrorCode.CANNOT_TARGET_SELF);
        }
        userCopyService.requireAvailable(inviteeId);
        if (memberRepository.existsByClubIdAndUserId(clubId, inviteeId)) {
            throw new AppException(ClubErrorCode.INVITEE_ALREADY_MEMBER);
        }
        LocalDateTime now = TimeUtils.now(clock);
        if (invitationRepository.findByClubIdAndInviteeIdAndStatus(clubId, inviteeId, InvitationStatus.PENDING)
                .filter(i -> !i.isExpired(now)).isPresent()) {
            throw new AppException(ClubErrorCode.INVITATION_ALREADY_PENDING);
        }
        int maxPending = clubProperties.getMaxPendingInvitationsPerClub();
        if (invitationRepository.countByClubIdAndStatus(clubId, InvitationStatus.PENDING) >= maxPending) {
            throw new AppException(ClubErrorCode.CLUB_LIMIT_REACHED_FOR_INVITATIONS, maxPending);
        }
        if (!socialClient.areFriends(me, inviteeId)) {
            throw new AppException(ClubErrorCode.INVITEE_NOT_FRIEND);
        }

        ClubInvitation saved = transaction.execute(status -> {
            permissionService.require(clubId, me, ClubPermission.MEMBER_INVITE);
            Club club = permissionService.requireActiveClub(clubId);
            if (memberRepository.existsByClubIdAndUserId(clubId, inviteeId)) {
                throw new AppException(ClubErrorCode.INVITEE_ALREADY_MEMBER);
            }
            // Lời mời cũ đã hết hạn mà job chưa quét vẫn giữ ux_invitations_pending: đóng nó trước khi tạo mới
            invitationRepository.findByClubIdAndInviteeIdAndStatus(clubId, inviteeId, InvitationStatus.PENDING)
                    .ifPresent(old -> {
                        if (!old.isExpired(now)) {
                            throw new AppException(ClubErrorCode.INVITATION_ALREADY_PENDING);
                        }
                        old.expire(now);
                        invitationRepository.flush();
                    });
            ClubInvitation invitation;
            try {
                invitation = invitationRepository.saveAndFlush(ClubInvitation.builder()
                        .clubId(clubId)
                        .inviterId(me)
                        .inviteeId(inviteeId)
                        .status(InvitationStatus.PENDING)
                        .createdAt(now)
                        .expiresAt(now.plus(clubProperties.getInvitationTtl()))
                        .build());
            } catch (DataIntegrityViolationException e) {
                // Hai người cùng mời một người cùng lúc: ux_invitations_pending chặn người sau
                throw new AppException(ClubErrorCode.INVITATION_ALREADY_PENDING);
            }
            eventPublisher.publishMemberInvited(club, invitation);
            return invitation;
        });
        return toResponses(List.of(Objects.requireNonNull(saved)), me).get(saved.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<InvitationResponse> getReceived(InvitationStatus status, int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        Specification<ClubInvitation> spec = Specification.where(ClubSpecifications.invitee(me))
                .and(ClubSpecifications.effectiveStatus(status == null ? InvitationStatus.PENDING : status, TimeUtils.now(clock)));
        return page(spec, page, size, me);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<InvitationResponse> getClubInvitations(String clubId, InvitationStatus status, int page, int size) {
        String me = SecurityUtils.getCurrentUserId();
        permissionService.require(clubId, me, ClubPermission.INVITATION_MANAGE);
        Specification<ClubInvitation> spec = Specification.where(ClubSpecifications.invitationClub(clubId))
                .and(ClubSpecifications.effectiveStatus(status, TimeUtils.now(clock)));
        return page(spec, page, size, me);
    }

    /**
     * Lời mời đã quá hạn thì lưu EXPIRED (commit) rồi mới báo lỗi: nếu ném lỗi ngay trong transaction
     * thì việc đánh dấu hết hạn cũng bị rollback.
     */
    @Override
    public ClubMemberResponse accept(Long invitationId) {
        String me = SecurityUtils.getCurrentUserId();
        LocalDateTime now = TimeUtils.now(clock);
        ClubMember member = transaction.execute(status -> {
            ClubInvitation invitation = loadReceived(invitationId, me);
            if (!invitation.isPending()) {
                throw new AppException(ClubErrorCode.INVITATION_NOT_PENDING);
            }
            if (invitation.isExpired(now)) {
                invitation.expire(now);
                return null;
            }
            Club club = clubRepository.findById(invitation.getClubId())
                    .filter(Club::isActive)
                    .orElseThrow(() -> new AppException(ClubErrorCode.CLUB_NOT_FOUND));
            return membershipWriter.acceptInvitation(invitation, club, now);
        });
        if (member == null) {
            throw new AppException(ClubErrorCode.INVITATION_NOT_PENDING);
        }
        return ClubMapper.toMember(member, userCopyService.summaries(List.of(me)));
    }

    @Override
    @Transactional
    public InvitationResponse decline(Long invitationId) {
        String me = SecurityUtils.getCurrentUserId();
        LocalDateTime now = TimeUtils.now(clock);
        ClubInvitation invitation = loadReceived(invitationId, me);
        if (invitation.isPending() && invitation.isExpired(now)) {
            throw new AppException(ClubErrorCode.INVITATION_NOT_PENDING);
        }
        invitation.decline(now);
        return toResponses(List.of(invitation), me).get(invitation.getId());
    }

    @Override
    @Transactional
    public InvitationResponse revoke(String clubId, Long invitationId) {
        String me = SecurityUtils.getCurrentUserId();
        // Kiểm tra là thành viên trước khi tìm lời mời: id số đoán được, người ngoài CLB không phân biệt được lời mời có
        // tồn tại hay không (luôn nhận lỗi quyền)
        permissionService.requireMember(clubId, me);
        ClubInvitation invitation = invitationRepository.findByIdAndClubId(invitationId, clubId)
                .orElseThrow(() -> new AppException(ClubErrorCode.INVITATION_NOT_FOUND));
        // Người mời tự thu hồi lời mời của mình; người khác cần quyền quản lý lời mời của CLB
        if (!me.equals(invitation.getInviterId())) {
            permissionService.require(clubId, me, ClubPermission.INVITATION_MANAGE);
        }
        invitation.revoke(TimeUtils.now(clock));
        return toResponses(List.of(invitation), me).get(invitation.getId());
    }

    // Của người khác cũng trả NOT_FOUND: không lộ id lời mời có tồn tại hay không
    private ClubInvitation loadReceived(Long invitationId, String me) {
        return invitationRepository.findById(invitationId)
                .filter(i -> i.getInviteeId().equals(me))
                .orElseThrow(() -> new AppException(ClubErrorCode.INVITATION_NOT_FOUND));
    }

    private PageResponse<InvitationResponse> page(Specification<ClubInvitation> spec, int page, int size, String me) {
        Page<ClubInvitation> invitations = invitationRepository.findAll(spec, PageRequest.of(page, size, NEWEST_FIRST));
        Map<Long, InvitationResponse> responses = toResponses(invitations.getContent(), me);
        return PageResponse.from(invitations.map(i -> responses.get(i.getId())));
    }

    // CLB (kèm myStatus của người xem) và người mời, người được mời của cả trang: không truy vấn theo từng dòng
    private Map<Long, InvitationResponse> toResponses(List<ClubInvitation> invitations, String me) {
        Map<Long, InvitationResponse> result = new HashMap<>();
        if (invitations.isEmpty()) {
            return result;
        }
        Set<String> clubIds = new LinkedHashSet<>();
        Set<String> userIds = new LinkedHashSet<>();
        for (ClubInvitation invitation : invitations) {
            clubIds.add(invitation.getClubId());
            userIds.add(invitation.getInviterId());
            userIds.add(invitation.getInviteeId());
        }
        Map<String, ClubSummaryResponse> clubs = viewAssembler.summaries(clubRepository.findAllById(clubIds), me);
        Map<String, UserSummaryResponse> users = userCopyService.summaries(userIds);
        LocalDateTime now = TimeUtils.now(clock);
        for (ClubInvitation invitation : invitations) {
            result.put(invitation.getId(), ClubMapper.toInvitation(invitation, clubs.get(invitation.getClubId()), users, now));
        }
        return result;
    }
}
