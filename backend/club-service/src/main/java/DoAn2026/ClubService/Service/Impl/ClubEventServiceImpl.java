package DoAn2026.ClubService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Configuration.ClubServiceProperties.CloudinaryProperties;
import DoAn2026.ClubService.Configuration.ClubServiceProperties.ClubProperties;
import DoAn2026.ClubService.Configuration.ClubServiceProperties.EventProperties;
import DoAn2026.ClubService.Dto.Request.ClubEventRequest;
import DoAn2026.ClubService.Dto.Response.AdminClubEventResponse;
import DoAn2026.ClubService.Dto.Response.ClubEventResponse;
import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubEvent;
import DoAn2026.ClubService.Entity.ClubEventParticipant;
import DoAn2026.ClubService.Entity.ClubMember;
import DoAn2026.ClubService.Enums.ClubEventPhase;
import DoAn2026.ClubService.Enums.ClubEventStatus;
import DoAn2026.ClubService.Enums.ClubEventType;
import DoAn2026.ClubService.Enums.ClubNotificationType;
import DoAn2026.ClubService.Enums.ClubPermission;
import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Event.ClubEventPublisher;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.ClubService.Repository.ClubEventParticipantRepository;
import DoAn2026.ClubService.Repository.ClubEventRepository;
import DoAn2026.ClubService.Repository.ClubEventRunRepository;
import DoAn2026.ClubService.Repository.ClubMemberRepository;
import DoAn2026.ClubService.Repository.ClubRepository;
import DoAn2026.ClubService.Service.ClubEventService;
import DoAn2026.ClubService.Service.ClubPermissionService;
import DoAn2026.ClubService.Service.ClubUserCopyService;
import DoAn2026.Common.Dto.ReasonRequest;
import DoAn2026.Common.Dto.UploadSignatureResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Exception.FieldValidationException;
import DoAn2026.Common.Media.CloudinaryClient;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Utils.TextUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Sự kiện CLB, phần ghi: tạo, sửa, duyệt, từ chối, hủy (Leader và admin), tham gia, rời. Phần đọc ở
 * ClubEventQueryServiceImpl (lớp này đã ~460 dòng nên không gộp hết vào một lớp).
 */
@Service
public class ClubEventServiceImpl implements ClubEventService {

    public static final String REFERENCE_CLUB_EVENT = "CLUB_EVENT";

    private final ClubEventRepository eventRepository;
    private final ClubEventParticipantRepository participantRepository;
    private final ClubEventRunRepository runRepository;
    private final ClubRepository clubRepository;
    private final ClubMemberRepository memberRepository;
    private final ClubPermissionService permissionService;
    private final ClubUserCopyService userCopyService;
    private final ClubEventViewAssembler viewAssembler;
    private final CloudinaryClient cloudinaryClient;
    private final ClubEventPublisher eventPublisher;
    private final ClubLifecycle clubLifecycle;
    private final MessageTranslator translator;
    private final CloudinaryProperties cloudinaryProperties;
    private final ClubProperties clubProperties;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public ClubEventServiceImpl(ClubEventRepository eventRepository,
                                ClubEventParticipantRepository participantRepository,
                                ClubEventRunRepository runRepository,
                                ClubRepository clubRepository,
                                ClubMemberRepository memberRepository,
                                ClubPermissionService permissionService,
                                ClubUserCopyService userCopyService,
                                ClubEventViewAssembler viewAssembler,
                                CloudinaryClient cloudinaryClient,
                                ClubEventPublisher eventPublisher,
                                ClubLifecycle clubLifecycle,
                                MessageTranslator translator,
                                CloudinaryProperties cloudinaryProperties,
                                ClubProperties clubProperties,
                                Clock clock,
                                PlatformTransactionManager transactionManager) {
        this.eventRepository = eventRepository;
        this.participantRepository = participantRepository;
        this.runRepository = runRepository;
        this.clubRepository = clubRepository;
        this.memberRepository = memberRepository;
        this.permissionService = permissionService;
        this.userCopyService = userCopyService;
        this.viewAssembler = viewAssembler;
        this.cloudinaryClient = cloudinaryClient;
        this.eventPublisher = eventPublisher;
        this.clubLifecycle = clubLifecycle;
        this.translator = translator;
        this.cloudinaryProperties = cloudinaryProperties;
        this.clubProperties = clubProperties;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /**
     * Leader tạo thì đăng luôn (không cần ai duyệt); Collaborator tạo thì chờ Leader duyệt.
     */
    @Override
    @Transactional
    public ClubEventResponse create(String clubId, ClubEventRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        ClubMember creator = permissionService.require(clubId, me, ClubPermission.EVENT_CREATE);
        Club club = permissionService.requireActiveClub(clubId);
        LocalDateTime now = TimeUtils.now(clock);
        validate(clubId, request, now);

        ClubEvent event = ClubEvent.builder()
                .clubId(clubId)
                .creatorId(me)
                .participantCount(0)
                .status(ClubEventStatus.PENDING_APPROVAL)
                .build();
        apply(event, request);
        if (creator.getRole().has(ClubPermission.EVENT_PUBLISH_DIRECTLY)) {
            event.setStatus(ClubEventStatus.PUBLISHED);
            event.setPublishedAt(now);
            event.setReviewedBy(me);
            event.setReviewedAt(now);
        }
        ClubEvent saved = eventRepository.saveAndFlush(event);
        if (saved.isPublished()) {
            markPublished(club, saved);
        } else {
            eventPublisher.publishEventSubmitted(club, saved,
                    memberRepository.findUserIdsByClubIdAndRoleIn(clubId, ClubRole.rolesWith(ClubPermission.EVENT_REVIEW)));
        }
        return viewAssembler.response(saved, me);
    }

    @Override
    @Transactional
    public ClubEventResponse update(String clubId, String eventId, ClubEventRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        ClubMember actor = permissionService.requireMember(clubId, me);
        ClubEvent event = loadVisible(clubId, eventId, actor);
        permissionService.requireCanManageEvent(actor, event);
        if (!event.isPending()) {
            throw new AppException(ClubErrorCode.EVENT_NOT_EDITABLE);
        }
        validate(clubId, request, TimeUtils.now(clock));
        String oldCover = event.getCoverPublicId();
        apply(event, request);
        if (oldCover != null && !oldCover.equals(event.getCoverPublicId())) {
            cloudinaryClient.deleteImageAfterCommit(oldCover);
        }
        return viewAssembler.response(event, me);
    }

    /**
     * Đã qua giờ bắt đầu thì lưu EXPIRED (commit) rồi mới báo lỗi: ném lỗi ngay trong transaction thì việc
     * chuyển trạng thái cũng bị rollback.
     */
    @Override
    public ClubEventResponse approve(String clubId, String eventId) {
        String me = SecurityUtils.getCurrentUserId();
        LocalDateTime now = TimeUtils.now(clock);
        ClubEvent approved = transaction.execute(status -> {
            ClubMember leader = permissionService.require(clubId, me, ClubPermission.EVENT_REVIEW);
            Club club = permissionService.requireActiveClub(clubId);
            ClubEvent event = loadVisible(clubId, eventId, leader);
            if (event.isOverduePending(now)) {
                event.expire();
                return null;
            }
            event.approve(me, now);
            markPublished(club, event);
            eventPublisher.notify(club, ClubNotificationType.EVENT_APPROVED, me, List.of(event.getCreatorId()),
                    REFERENCE_CLUB_EVENT, event.getId().toString(), Map.of("eventName", event.getName()));
            return event;
        });
        if (approved == null) {
            throw new AppException(ClubErrorCode.EVENT_NOT_PENDING);
        }
        return viewAssembler.response(approved, me);
    }

    @Override
    @Transactional
    public ClubEventResponse reject(String clubId, String eventId, String rejectReason) {
        String me = SecurityUtils.getCurrentUserId();
        ClubMember leader = permissionService.require(clubId, me, ClubPermission.EVENT_REVIEW);
        Club club = permissionService.requireActiveClub(clubId);
        ClubEvent event = loadVisible(clubId, eventId, leader);
        String reason = rejectReason.trim();
        event.reject(me, reason, TimeUtils.now(clock));
        eventPublisher.notify(club, ClubNotificationType.EVENT_REJECTED, me, List.of(event.getCreatorId()),
                REFERENCE_CLUB_EVENT, event.getId().toString(), Map.of("eventName", event.getName(), "reason", reason));
        return viewAssembler.response(event, me);
    }

    /**
     * Leader kết thúc sớm sự kiện đã đăng đang diễn ra: dời endAt về bây giờ nên sự kiện chuyển sang ENDED, bảng xếp
     * hạng giữ nguyên, buổi chạy sau thời điểm này không còn được tính. Khác với hủy (kết quả bỏ đi).
     */
    @Override
    @Transactional
    public ClubEventResponse finish(String clubId, String eventId) {
        String me = SecurityUtils.getCurrentUserId();
        ClubMember leader = permissionService.require(clubId, me, ClubPermission.EVENT_FINISH);
        permissionService.requireActiveClub(clubId);
        ClubEvent event = loadVisible(clubId, eventId, leader);
        LocalDateTime now = TimeUtils.now(clock);
        if (!event.isPublished() || event.phase(now) != ClubEventPhase.ONGOING) {
            throw new AppException(ClubErrorCode.EVENT_NOT_ONGOING);
        }
        // Entity đang được quản lý trong transaction: đổi endAt là đủ, Hibernate tự ghi khi commit
        event.setEndAt(now);
        return viewAssembler.response(event, me);
    }

    /**
     * Tạm dừng sự kiện đã đăng chưa kết thúc (Leader, hoặc Collaborator tạo sự kiện): trong lúc tạm dừng buổi chạy kết
     * thúc không được tính, không ai tham gia mới. Giờ kết thúc giữ nguyên. Báo người tham gia.
     */
    @Override
    @Transactional
    public ClubEventResponse pause(String clubId, String eventId) {
        return togglePause(clubId, eventId, true);
    }

    @Override
    @Transactional
    public ClubEventResponse resume(String clubId, String eventId) {
        return togglePause(clubId, eventId, false);
    }

    private ClubEventResponse togglePause(String clubId, String eventId, boolean pause) {
        String me = SecurityUtils.getCurrentUserId();
        ClubMember actor = permissionService.requireMember(clubId, me);
        Club club = permissionService.requireActiveClub(clubId);
        ClubEvent event = loadVisible(clubId, eventId, actor);
        permissionService.requireCanManageEvent(actor, event);
        LocalDateTime now = TimeUtils.now(clock);
        if (pause) {
            event.pause(now);
        } else {
            event.resume(now);
        }
        List<String> recipients = participantRepository.findUserIdsByEventId(eventId).stream()
                .filter(id -> !id.equals(me)).toList();
        eventPublisher.notify(club, pause ? ClubNotificationType.EVENT_PAUSED : ClubNotificationType.EVENT_RESUMED, me,
                recipients, REFERENCE_CLUB_EVENT, event.getId(), Map.of("eventName", event.getName()));
        return viewAssembler.response(event, me);
    }

    /**
     * Leader hủy được mọi sự kiện chờ duyệt hoặc đã đăng mà chưa kết thúc; người tạo (Collaborator) hủy được sự kiện
     * của mình (chờ duyệt hoặc đã đăng chưa kết thúc). Collaborator hủy sự kiện đã đăng thì Leader cũng được báo.
     */
    @Override
    @Transactional
    public ClubEventResponse cancel(String clubId, String eventId, ReasonRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        ClubMember actor = permissionService.requireMember(clubId, me);
        Club club = permissionService.requireActiveClub(clubId);
        ClubEvent event = loadVisible(clubId, eventId, actor);
        permissionService.requireCanManageEvent(actor, event);
        // Người hủy chỉ quản lý sự kiện của mình (Collaborator): báo thêm người quản lý mọi sự kiện (Leader)
        List<String> extra = actor.getRole().has(ClubPermission.EVENT_MANAGE_ANY) ? List.of()
                : memberRepository.findUserIdsByClubIdAndRoleIn(clubId, ClubRole.rolesWith(ClubPermission.EVENT_MANAGE_ANY));
        clubLifecycle.cancelEvent(club, event, me, request.getReason().trim(), TimeUtils.now(clock), extra);
        return viewAssembler.response(event, me);
    }

    /**
     * Cộng participant_count bằng một câu UPDATE có điều kiện (còn chỗ mới cộng) rồi mới chèn dòng:
     * hai người tham gia cùng lúc không vượt giới hạn; chèn lỗi thì cả transaction rollback.
     */
    @Override
    @Transactional
    public ClubEventResponse join(String clubId, String eventId) {
        String me = SecurityUtils.getCurrentUserId();
        ClubMember member = permissionService.require(clubId, me, ClubPermission.EVENT_PARTICIPATE);
        ClubEvent event = loadVisible(clubId, eventId, member);
        LocalDateTime now = TimeUtils.now(clock);
        if (!event.isJoinable(now)) {
            throw new AppException(ClubErrorCode.EVENT_NOT_JOINABLE);
        }
        if (participantRepository.existsByEventIdAndUserId(eventId, me)) {
            throw new AppException(ClubErrorCode.EVENT_ALREADY_JOINED);
        }
        if (eventRepository.incrementParticipantCount(eventId) == 0) {
            throw new AppException(ClubErrorCode.EVENT_FULL, event.getMaxParticipants());
        }
        try {
            participantRepository.saveAndFlush(ClubEventParticipant.builder()
                    .eventId(eventId)
                    .userId(me)
                    .joinedAt(now)
                    .build());
        } catch (DataIntegrityViolationException e) {
            // Bấm tham gia hai lần cùng lúc: ux_event_participants chặn lần thứ hai
            throw new AppException(ClubErrorCode.EVENT_ALREADY_JOINED);
        }
        // Đồng bộ bản trong bộ nhớ (cột không được Hibernate ghi khi flush)
        event.setParticipantCount(event.getParticipantCount() + 1);
        return viewAssembler.response(event, me);
    }

    // Không cho rời khi đã bắt đầu: tránh rời lúc đang thua để làm đẹp bảng xếp hạng
    @Override
    @Transactional
    public void leave(String clubId, String eventId) {
        String me = SecurityUtils.getCurrentUserId();
        ClubMember member = permissionService.require(clubId, me, ClubPermission.EVENT_PARTICIPATE);
        ClubEvent event = loadVisible(clubId, eventId, member);
        ClubEventParticipant participant = participantRepository.findByEventIdAndUserId(eventId, me)
                .orElseThrow(() -> new AppException(ClubErrorCode.EVENT_NOT_JOINED));
        if (event.phase(TimeUtils.now(clock)) != ClubEventPhase.UPCOMING) {
            throw new AppException(ClubErrorCode.EVENT_ALREADY_STARTED);
        }
        participantRepository.delete(participant);
        participantRepository.flush();
        eventRepository.decrementParticipantCount(eventId);
    }

    @Override
    @Transactional(readOnly = true)
    public UploadSignatureResponse createCoverSignature(String clubId) {
        permissionService.require(clubId, SecurityUtils.getCurrentUserId(), ClubPermission.EVENT_CREATE);
        return cloudinaryClient.sign(coverFolder(clubId));
    }

    // ---------- Admin hệ thống hủy sự kiện của mọi CLB (trước đây AdminClubEventService) ----------

    /**
     * Cùng logic hủy của Leader (API 33) với quyền admin: hủy được sự kiện chờ duyệt hoặc đã đăng chưa kết thúc,
     * bất kể trạng thái CLB. Báo cho người tham gia và Leader (Leader không phải người hủy).
     */
    @Override
    @Transactional
    public AdminClubEventResponse cancelByAdmin(String eventId, String reason) {
        String me = SecurityUtils.getCurrentUserId();
        ClubEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new AppException(ClubErrorCode.EVENT_NOT_FOUND));
        Club club = clubRepository.findById(event.getClubId())
                .orElseThrow(() -> new AppException(ClubErrorCode.CLUB_NOT_FOUND));
        List<String> leader = memberRepository.findFirstByClubIdAndRole(club.getId(), ClubRole.LEADER)
                .map(ClubMember::getUserId).map(List::of).orElse(List.of());
        clubLifecycle.cancelEvent(club, event, me, reason, TimeUtils.now(clock), leader);
        return viewAssembler.adminResponses(List.of(event), me).get(eventId);
    }

    // ---------- Nội bộ ----------

    private ClubEvent loadVisible(String clubId, String eventId, ClubMember viewer) {
        return EventVisibility.loadVisible(eventRepository, permissionService, clubId, eventId, viewer);
    }

    // Đăng sự kiện: tăng bộ đếm của CLB và báo cho mọi thành viên (trừ người tạo)
    private void markPublished(Club club, ClubEvent event) {
        clubRepository.addPublishedEventCount(club.getId(), 1);
        club.setPublishedEventCount(club.getPublishedEventCount() + 1);
        eventPublisher.publishEventPublished(club, event, memberRepository.findUserIdsByClubId(club.getId()));
    }

    private void apply(ClubEvent event, ClubEventRequest request) {
        event.setName(request.getName().trim());
        event.setDescription(request.getDescription().trim());
        event.setType(request.getType());
        event.setTargetDistanceMeters(request.getType() == ClubEventType.FASTEST_TIME ? request.getTargetDistanceMeters() : null);
        event.setStartAt(request.getStartAt());
        event.setEndAt(request.getEndAt());
        event.setMaxParticipants(request.getMaxParticipants());
        event.setCoverPublicId(TextUtils.trimToNull(request.getCoverPublicId()));
        event.setCoverUrl(TextUtils.trimToNull(request.getCoverUrl()));
    }

    /**
     * Phần cần thời điểm hiện tại và cấu hình (giới hạn thời lượng, quãng đường, số người); kiểm tra chéo
     * không phụ thuộc cấu hình nằm ở @ValidClubEvent, ở đây kiểm tra lại để service an toàn khi gọi trực tiếp.
     */
    void validate(String clubId, ClubEventRequest request, LocalDateTime now) {
        EventProperties limits = clubProperties.getEvent();
        Integer target = request.getTargetDistanceMeters();
        int minTarget = limits.getMinTargetDistanceMeters();
        int maxTarget = limits.getMaxTargetDistanceMeters();
        boolean targetValid = request.getType() == ClubEventType.FASTEST_TIME
                ? target != null && target >= minTarget && target <= maxTarget
                : target == null;
        if (!targetValid) {
            throw new AppException(ClubErrorCode.INVALID_EVENT_TARGET, minTarget, maxTarget);
        }

        LocalDateTime startAt = request.getStartAt();
        LocalDateTime endAt = request.getEndAt();
        if (!startAt.isAfter(now)) {
            throw invalidWindow("club.event.window.start_in_past");
        }
        if (startAt.isAfter(now.plus(limits.getMaxStartAhead()))) {
            throw invalidWindow("club.event.window.start_too_far", limits.getMaxStartAhead().toDays());
        }
        if (!endAt.isAfter(startAt)) {
            throw invalidWindow("club.event.window.end_before_start");
        }
        Duration duration = Duration.between(startAt, endAt);
        if (duration.compareTo(limits.getMinDuration()) < 0) {
            throw invalidWindow("club.event.window.too_short", limits.getMinDuration().toMinutes());
        }
        if (duration.compareTo(limits.getMaxDuration()) > 0) {
            throw invalidWindow("club.event.window.too_long", limits.getMaxDuration().toDays());
        }

        if (request.getMaxParticipants() != null && request.getMaxParticipants() > limits.getMaxParticipantsLimit()) {
            throw new FieldValidationException("maxParticipants", "club.validation.event.max_participants_limit");
        }
        String coverPublicId = TextUtils.trimToNull(request.getCoverPublicId());
        if (coverPublicId != null) {
            cloudinaryClient.validateImage(request.getCoverUrl(), coverPublicId, coverFolder(clubId));
        }
    }

    // Lý do cụ thể đã dịch theo Accept-Language, chèn vào {0} của "Thời gian sự kiện không hợp lệ: {0}"
    private AppException invalidWindow(String reasonKey, Object... args) {
        return new AppException(ClubErrorCode.INVALID_EVENT_WINDOW, translator.get(reasonKey, args));
    }

    private String coverFolder(String clubId) {
        return cloudinaryProperties.getClubFolderPrefix() + "/" + clubId + "/" + clubProperties.getEventFolderSuffix();
    }
}
