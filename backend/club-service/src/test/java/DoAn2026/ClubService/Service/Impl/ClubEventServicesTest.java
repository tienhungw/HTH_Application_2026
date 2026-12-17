package DoAn2026.ClubService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Configuration.ClubServiceProperties.CloudinaryProperties;
import DoAn2026.ClubService.Configuration.ClubServiceProperties.ClubProperties;
import DoAn2026.ClubService.Dto.Request.ClubEventRequest;
import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubEvent;
import DoAn2026.ClubService.Entity.ClubEventParticipant;
import DoAn2026.ClubService.Entity.ClubMember;
import DoAn2026.ClubService.Enums.ClubEventPhase;
import DoAn2026.ClubService.Enums.ClubEventStatus;
import DoAn2026.ClubService.Enums.ClubEventType;
import DoAn2026.ClubService.Enums.ClubNotificationType;
import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Enums.ClubStatus;
import DoAn2026.ClubService.Enums.ClubVisibility;
import DoAn2026.ClubService.Event.ClubEventPublisher;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.ClubService.Repository.ClubEventParticipantRepository;
import DoAn2026.ClubService.Repository.ClubEventRepository;
import DoAn2026.ClubService.Repository.ClubEventRunRepository;
import DoAn2026.ClubService.Repository.ClubMemberRepository;
import DoAn2026.ClubService.Repository.ClubRepository;
import DoAn2026.ClubService.Service.ClubPermissionService;
import DoAn2026.ClubService.Service.ClubUserCopyService;
import DoAn2026.Common.Dto.ReasonRequest;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Media.CloudinaryClient;
import DoAn2026.Common.Utils.MessageTranslator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ClubEventServiceImpl với ClubPermissionService thật (chỉ mock repository) để kiểm đúng quy tắc phân quyền.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ClubEventServicesTest {

    private static final String CLUB = "cccccccc-0000-0000-0000-000000000001";
    private static final String LEADER = "aaaaaaaa-0000-0000-0000-000000000001";
    private static final String COLLAB = "bbbbbbbb-0000-0000-0000-000000000002";
    private static final String MEMBER = "dddddddd-0000-0000-0000-000000000003";
    private static final LocalDateTime NOW = TimeUtils.parse("2026-11-01T03:00:00Z");

    @Mock
    private ClubEventRepository eventRepository;
    @Mock
    private ClubEventParticipantRepository participantRepository;
    @Mock
    private ClubEventRunRepository runRepository;
    @Mock
    private ClubRepository clubRepository;
    @Mock
    private ClubMemberRepository memberRepository;
    @Mock
    private ClubUserCopyService userCopyService;
    @Mock
    private ClubEventViewAssembler viewAssembler;
    @Mock
    private CloudinaryClient cloudinaryClient;
    @Mock
    private ClubEventPublisher eventPublisher;
    @Mock
    private MessageTranslator translator;
    @Mock
    private PlatformTransactionManager transactionManager;
    @Mock
    private DoAn2026.ClubService.Repository.ClubJoinRequestRepository joinRequestRepository;
    @Mock
    private DoAn2026.ClubService.Repository.ClubInvitationRepository invitationRepository;
    @Mock
    private ClubEventCleanup eventCleanup;

    private ClubEventServiceImpl service;
    private ClubEventQueryServiceImpl queryService;
    private Club club;
    private final Map<String, ClubMember> members = new HashMap<>();

    @BeforeEach
    void setUp() {
        ClubPermissionService permissionService = new ClubPermissionService(clubRepository, memberRepository);
        service = new ClubEventServiceImpl(eventRepository, participantRepository, runRepository, clubRepository,
                memberRepository, permissionService, userCopyService, viewAssembler, cloudinaryClient, eventPublisher,
                new ClubLifecycle(clubRepository, memberRepository, joinRequestRepository, invitationRepository,
                        participantRepository, eventCleanup, eventPublisher),
                translator, new CloudinaryProperties(), new ClubProperties(), Clock.fixed(TimeUtils.toInstant(NOW), ZoneOffset.UTC),
                transactionManager);
        // Phần đọc tách sang ClubEventQueryServiceImpl
        queryService = new ClubEventQueryServiceImpl(eventRepository, participantRepository, memberRepository, viewAssembler,
                Clock.fixed(TimeUtils.toInstant(NOW), ZoneOffset.UTC), permissionService, runRepository, userCopyService);
        club = Club.builder().id(CLUB).name("Hà Nội Runners").status(ClubStatus.ACTIVE).visibility(ClubVisibility.PUBLIC)
                .publishedEventCount(0).build();
        when(clubRepository.findById(CLUB)).thenReturn(Optional.of(club));
        put(LEADER, ClubRole.LEADER);
        put(COLLAB, ClubRole.COLLABORATOR);
        put(MEMBER, ClubRole.MEMBER);
        when(memberRepository.findByClubIdAndUserId(eq(CLUB), any()))
                .thenAnswer(inv -> Optional.ofNullable(members.get(inv.<String>getArgument(1))));
        when(memberRepository.findFirstByClubIdAndRole(CLUB, ClubRole.LEADER)).thenReturn(Optional.of(members.get(LEADER)));
        // Người nhận theo quyền (duyệt sự kiện, quản lý mọi sự kiện): chỉ Leader
        when(memberRepository.findUserIdsByClubIdAndRoleIn(CLUB, Set.of(ClubRole.LEADER))).thenReturn(List.of(LEADER));
        when(memberRepository.findUserIdsByClubId(CLUB)).thenReturn(List.of(LEADER, COLLAB, MEMBER));
        when(eventRepository.saveAndFlush(any())).thenAnswer(inv -> {
            ClubEvent e = inv.getArgument(0);
            e.setId(UUID.randomUUID().toString());
            return e;
        });
        when(eventRepository.incrementParticipantCount(any())).thenReturn(1);
        // Trả nguyên key để test so được lý do; cần cả hai dạng vì varargs rỗng không khớp any()
        when(translator.get(anyString())).thenAnswer(inv -> inv.getArgument(0));
        when(translator.get(anyString(), any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ---------- Tạo ----------

    @Test
    void create_byLeader_isPublishedImmediately() {
        login(LEADER);

        service.create(CLUB, distance().build());

        ClubEvent saved = saved();
        assertThat(saved.getStatus()).isEqualTo(ClubEventStatus.PUBLISHED);
        assertThat(saved.getPublishedAt()).isEqualTo(NOW);
        assertThat(saved.getReviewedBy()).isEqualTo(LEADER);
        verify(clubRepository).addPublishedEventCount(CLUB, 1);
        verify(eventPublisher).publishEventPublished(club, saved, List.of(LEADER, COLLAB, MEMBER));
        verify(eventPublisher, never()).publishEventSubmitted(any(), any(), any());
    }

    @Test
    void create_byCollaborator_waitsForLeader() {
        login(COLLAB);

        service.create(CLUB, distance().build());

        ClubEvent saved = saved();
        assertThat(saved.getStatus()).isEqualTo(ClubEventStatus.PENDING_APPROVAL);
        assertThat(saved.getPublishedAt()).isNull();
        verify(eventPublisher).publishEventSubmitted(club, saved, List.of(LEADER));
        verify(clubRepository, never()).addPublishedEventCount(any(), any(int.class));
    }

    @Test
    void create_byMember_isDenied() {
        login(MEMBER);

        assertErrorCode(() -> service.create(CLUB, distance().build()), ClubErrorCode.CLUB_PERMISSION_DENIED);
    }

    @Test
    void create_fastestTimeWithoutTarget_isInvalidTarget() {
        login(LEADER);

        assertThatThrownBy(() -> service.create(CLUB, distance().type(ClubEventType.FASTEST_TIME).build()))
                .isInstanceOfSatisfying(AppException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ClubErrorCode.INVALID_EVENT_TARGET);
                    assertThat(ex.getArgs()).containsExactly(1000, 100000);
                });
    }

    @Test
    void create_distanceChallengeWithTarget_isInvalidTarget() {
        login(LEADER);

        assertErrorCode(() -> service.create(CLUB, distance().targetDistanceMeters(5000).build()),
                ClubErrorCode.INVALID_EVENT_TARGET);
    }

    @Test
    void create_endNotAfterStart_isInvalidWindow() {
        login(LEADER);
        LocalDateTime start = NOW.plus(Duration.ofDays(1));

        assertThatThrownBy(() -> service.create(CLUB, distance().startAt(start).endAt(start).build()))
                .isInstanceOfSatisfying(AppException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ClubErrorCode.INVALID_EVENT_WINDOW);
                    assertThat(ex.getArgs()).containsExactly("club.event.window.end_before_start");
                });
    }

    @Test
    void create_longerThan90Days_isInvalidWindow() {
        login(LEADER);
        LocalDateTime start = NOW.plus(Duration.ofDays(1));

        assertThatThrownBy(() -> service.create(CLUB, distance().startAt(start).endAt(start.plus(Duration.ofDays(91))).build()))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getArgs()).containsExactly("club.event.window.too_long"));
    }

    @Test
    void create_startingInThePast_isInvalidWindow() {
        login(LEADER);

        assertErrorCode(() -> service.create(CLUB, distance().startAt(NOW.minusSeconds(1)).build()),
                ClubErrorCode.INVALID_EVENT_WINDOW);
    }

    // ---------- Duyệt ----------

    @Test
    void approve_afterStart_expiresEventAndIsNotPending() {
        login(LEADER);
        ClubEvent event = stored(ClubEventStatus.PENDING_APPROVAL, NOW.minusSeconds(60), NOW.plus(Duration.ofDays(1)));

        assertErrorCode(() -> service.approve(CLUB, event.getId()), ClubErrorCode.EVENT_NOT_PENDING);
        assertThat(event.getStatus()).isEqualTo(ClubEventStatus.EXPIRED);
        verify(clubRepository, never()).addPublishedEventCount(any(), any(int.class));
    }

    @Test
    void approve_beforeStart_publishesAndNotifiesCreator() {
        login(LEADER);
        ClubEvent event = stored(ClubEventStatus.PENDING_APPROVAL, NOW.plus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));

        service.approve(CLUB, event.getId());

        assertThat(event.getStatus()).isEqualTo(ClubEventStatus.PUBLISHED);
        assertThat(event.getReviewedBy()).isEqualTo(LEADER);
        verify(clubRepository).addPublishedEventCount(CLUB, 1);
        verify(eventPublisher).publishEventPublished(eq(club), eq(event), any());
        verify(eventPublisher).notify(club, ClubNotificationType.EVENT_APPROVED, LEADER, List.of(COLLAB),
                ClubEventServiceImpl.REFERENCE_CLUB_EVENT, event.getId().toString(), Map.of("eventName", event.getName()));
    }

    @Test
    void approve_byCollaborator_isDenied() {
        login(COLLAB);
        ClubEvent event = stored(ClubEventStatus.PENDING_APPROVAL, NOW.plus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));

        assertErrorCode(() -> service.approve(CLUB, event.getId()), ClubErrorCode.CLUB_PERMISSION_DENIED);
        assertThat(event.getStatus()).isEqualTo(ClubEventStatus.PENDING_APPROVAL);
    }

    // ---------- Xem, hủy ----------

    @Test
    void member_cannotSeePendingEvent() {
        login(MEMBER);
        ClubEvent event = stored(ClubEventStatus.PENDING_APPROVAL, NOW.plus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));

        assertErrorCode(() -> queryService.getEvent(CLUB, event.getId()), ClubErrorCode.EVENT_NOT_FOUND);
    }

    @Test
    void leader_finishesOngoingEvent_endAtBecomesNow() {
        login(LEADER);
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));

        service.finish(CLUB, event.getId());

        assertThat(event.getEndAt()).isEqualTo(NOW);
        assertThat(event.phase(NOW)).isEqualTo(ClubEventPhase.ENDED);
        assertThat(event.getStatus()).isEqualTo(ClubEventStatus.PUBLISHED);
    }

    @Test
    void finish_upcomingEvent_isRejected() {
        login(LEADER);
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.plus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));

        assertErrorCode(() -> service.finish(CLUB, event.getId()), ClubErrorCode.EVENT_NOT_ONGOING);
    }

    @Test
    void finish_byCollaborator_isForbidden() {
        login(COLLAB);
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));

        assertThatThrownBy(() -> service.finish(CLUB, event.getId())).isInstanceOf(AppException.class);
        assertThat(event.getEndAt()).isEqualTo(NOW.plus(Duration.ofDays(2)));
    }

    @Test
    void outsider_seesPublishedEventOfPublicClub() {
        String outsider = "eeeeeeee-0000-0000-0000-000000000004";
        login(outsider);
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));

        queryService.getEvent(CLUB, event.getId());

        verify(viewAssembler).response(event, outsider);
    }

    @Test
    void outsider_cannotSeePendingEventOfPublicClub() {
        login("eeeeeeee-0000-0000-0000-000000000004");
        ClubEvent event = stored(ClubEventStatus.PENDING_APPROVAL, NOW.plus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));

        assertErrorCode(() -> queryService.getEvent(CLUB, event.getId()), ClubErrorCode.EVENT_NOT_FOUND);
    }

    @Test
    void outsider_ofPrivateClub_getsNotClubMember() {
        club.setVisibility(ClubVisibility.PRIVATE);
        login("eeeeeeee-0000-0000-0000-000000000004");
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));

        assertErrorCode(() -> queryService.getEvent(CLUB, event.getId()), ClubErrorCode.NOT_CLUB_MEMBER);
        assertErrorCode(() -> queryService.getLeaderboard(CLUB, event.getId(), 0, 20), ClubErrorCode.NOT_CLUB_MEMBER);
    }

    @Test
    void collaborator_seesOwnPendingEvent() {
        login(COLLAB);
        ClubEvent event = stored(ClubEventStatus.PENDING_APPROVAL, NOW.plus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));

        queryService.getEvent(CLUB, event.getId());

        verify(viewAssembler).response(event, COLLAB);
    }

    @Test
    void cancel_publishedByLeader_decrementsCounterAndNotifiesParticipants() {
        login(LEADER);
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.plus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));
        when(participantRepository.findUserIdsByEventId(event.getId())).thenReturn(List.of(MEMBER));

        service.cancel(CLUB, event.getId(), new ReasonRequest("Trùng lịch giải chạy"));

        assertThat(event.getStatus()).isEqualTo(ClubEventStatus.CANCELLED);
        verify(clubRepository).addPublishedEventCount(CLUB, -1);
        verify(eventPublisher).notify(club, ClubNotificationType.EVENT_CANCELLED, LEADER, Set.of(MEMBER),
                ClubEventServiceImpl.REFERENCE_CLUB_EVENT, event.getId().toString(),
                Map.of("eventName", event.getName(), "reason", "Trùng lịch giải chạy"));
    }

    @Test
    void cancel_publishedByCreatorCollaborator_cancelsAndAlsoNotifiesLeader() {
        login(COLLAB);
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.plus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));
        when(participantRepository.findUserIdsByEventId(event.getId())).thenReturn(List.of(MEMBER));

        service.cancel(CLUB, event.getId(), new ReasonRequest("Không tổ chức nữa"));

        assertThat(event.getStatus()).isEqualTo(ClubEventStatus.CANCELLED);
        verify(eventPublisher).notify(club, ClubNotificationType.EVENT_CANCELLED, COLLAB, Set.of(LEADER, MEMBER),
                ClubEventServiceImpl.REFERENCE_CLUB_EVENT, event.getId().toString(),
                Map.of("eventName", event.getName(), "reason", "Không tổ chức nữa"));
    }

    @Test
    void cancel_byCollaboratorNotCreator_isDenied() {
        login(COLLAB);
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.plus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));
        event.setCreatorId(LEADER);

        assertErrorCode(() -> service.cancel(CLUB, event.getId(), new ReasonRequest("Không tổ chức nữa")),
                ClubErrorCode.CLUB_PERMISSION_DENIED);
        assertThat(event.getStatus()).isEqualTo(ClubEventStatus.PUBLISHED);
    }

    // ---------- Tạm dừng / tiếp tục ----------

    @Test
    void pause_ongoingByCreatorCollaborator_pausesAndNotifiesParticipants() {
        login(COLLAB);
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));
        when(participantRepository.findUserIdsByEventId(event.getId())).thenReturn(List.of(MEMBER, COLLAB));

        service.pause(CLUB, event.getId());

        assertThat(event.getPausedAt()).isEqualTo(NOW);
        assertThat(event.isJoinable(NOW)).isFalse();
        verify(eventPublisher).notify(club, ClubNotificationType.EVENT_PAUSED, COLLAB, List.of(MEMBER),
                ClubEventServiceImpl.REFERENCE_CLUB_EVENT, event.getId(), Map.of("eventName", event.getName()));
    }

    @Test
    void pause_alreadyPaused_isNotPausable() {
        login(LEADER);
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));
        event.setPausedAt(NOW.minus(Duration.ofHours(1)));

        assertErrorCode(() -> service.pause(CLUB, event.getId()), ClubErrorCode.EVENT_NOT_PAUSABLE);
    }

    @Test
    void pause_pendingOrEnded_isNotPausable() {
        login(LEADER);
        ClubEvent pending = stored(ClubEventStatus.PENDING_APPROVAL, NOW.plus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));
        ClubEvent ended = stored(ClubEventStatus.PUBLISHED, NOW.minus(Duration.ofDays(2)), NOW.minus(Duration.ofDays(1)));

        assertErrorCode(() -> service.pause(CLUB, pending.getId()), ClubErrorCode.EVENT_NOT_PAUSABLE);
        assertErrorCode(() -> service.pause(CLUB, ended.getId()), ClubErrorCode.EVENT_NOT_PAUSABLE);
    }

    @Test
    void pause_byMember_isDenied() {
        login(MEMBER);
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));

        assertErrorCode(() -> service.pause(CLUB, event.getId()), ClubErrorCode.CLUB_PERMISSION_DENIED);
        assertThat(event.isPaused()).isFalse();
    }

    @Test
    void resume_pausedByLeader_clearsPauseAndKeepsEndAt() {
        login(LEADER);
        LocalDateTime end = NOW.plus(Duration.ofDays(2));
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.minus(Duration.ofDays(1)), end);
        event.setPausedAt(NOW.minus(Duration.ofHours(3)));

        service.resume(CLUB, event.getId());

        assertThat(event.isPaused()).isFalse();
        assertThat(event.getEndAt()).isEqualTo(end);
        assertThat(event.isJoinable(NOW)).isTrue();
    }

    @Test
    void resume_notPaused_isNotPaused() {
        login(LEADER);
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));

        assertErrorCode(() -> service.resume(CLUB, event.getId()), ClubErrorCode.EVENT_NOT_PAUSED);
    }

    @Test
    void cancel_endedEvent_isNotCancellable() {
        login(LEADER);
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.minus(Duration.ofDays(2)), NOW.minus(Duration.ofDays(1)));

        assertErrorCode(() -> service.cancel(CLUB, event.getId(), new ReasonRequest("Hủy sau khi kết thúc")),
                ClubErrorCode.EVENT_NOT_CANCELLABLE);
    }

    // ---------- Tham gia ----------

    @Test
    void join_fullEvent_isFull() {
        login(MEMBER);
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.plus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)));
        event.setMaxParticipants(2);
        when(eventRepository.incrementParticipantCount(event.getId())).thenReturn(0);

        assertThatThrownBy(() -> service.join(CLUB, event.getId()))
                .isInstanceOfSatisfying(AppException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ClubErrorCode.EVENT_FULL);
                    assertThat(ex.getArgs()).containsExactly(2);
                });
        verify(participantRepository, never()).saveAndFlush(any());
    }

    @Test
    void join_endedEvent_isNotJoinable() {
        login(MEMBER);
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.minus(Duration.ofDays(2)), NOW.minus(Duration.ofDays(1)));

        assertErrorCode(() -> service.join(CLUB, event.getId()), ClubErrorCode.EVENT_NOT_JOINABLE);
    }

    @Test
    void join_ongoingEvent_isAllowed() {
        login(MEMBER);
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.minus(Duration.ofHours(1)), NOW.plus(Duration.ofDays(1)));

        service.join(CLUB, event.getId());

        ArgumentCaptor<ClubEventParticipant> participant = ArgumentCaptor.forClass(ClubEventParticipant.class);
        verify(participantRepository).saveAndFlush(participant.capture());
        assertThat(participant.getValue().getJoinedAt()).isEqualTo(NOW);
        assertThat(event.getParticipantCount()).isEqualTo(1);
    }

    @Test
    void leave_afterStart_isAlreadyStarted() {
        login(MEMBER);
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.minus(Duration.ofHours(1)), NOW.plus(Duration.ofDays(1)));
        when(participantRepository.findByEventIdAndUserId(event.getId(), MEMBER))
                .thenReturn(Optional.of(ClubEventParticipant.builder().eventId(event.getId()).userId(MEMBER).build()));

        assertErrorCode(() -> service.leave(CLUB, event.getId()), ClubErrorCode.EVENT_ALREADY_STARTED);
        verify(participantRepository, never()).delete(any());
    }

    @Test
    void leave_beforeStart_deletesAndDecrements() {
        login(MEMBER);
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.plus(Duration.ofHours(1)), NOW.plus(Duration.ofDays(1)));
        ClubEventParticipant participant = ClubEventParticipant.builder().eventId(event.getId()).userId(MEMBER).build();
        when(participantRepository.findByEventIdAndUserId(event.getId(), MEMBER)).thenReturn(Optional.of(participant));

        service.leave(CLUB, event.getId());

        verify(participantRepository).delete(participant);
        verify(eventRepository).decrementParticipantCount(event.getId());
    }

    @Test
    void leave_withoutJoining_isNotJoined() {
        login(MEMBER);
        ClubEvent event = stored(ClubEventStatus.PUBLISHED, NOW.plus(Duration.ofHours(1)), NOW.plus(Duration.ofDays(1)));

        assertErrorCode(() -> service.leave(CLUB, event.getId()), ClubErrorCode.EVENT_NOT_JOINED);
    }

    private ClubEvent saved() {
        ArgumentCaptor<ClubEvent> saved = ArgumentCaptor.forClass(ClubEvent.class);
        verify(eventRepository).saveAndFlush(saved.capture());
        return saved.getValue();
    }

    private ClubEvent stored(ClubEventStatus status, LocalDateTime startAt, LocalDateTime endAt) {
        ClubEvent event = ClubEvent.builder()
                .id(UUID.randomUUID().toString())
                .clubId(CLUB)
                .creatorId(COLLAB)
                .name("Thử thách 100 km")
                .description("Chạy càng nhiều càng tốt")
                .type(ClubEventType.DISTANCE_CHALLENGE)
                .startAt(startAt)
                .endAt(endAt)
                .status(status)
                .publishedAt(status == ClubEventStatus.PUBLISHED ? NOW.minus(Duration.ofDays(3)) : null)
                .build();
        when(eventRepository.findByIdAndClubId(event.getId(), CLUB)).thenReturn(Optional.of(event));
        return event;
    }

    private void put(String userId, ClubRole role) {
        members.put(userId, ClubMember.builder().id(ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE)).clubId(CLUB).userId(userId).role(role).build());
    }

    private static ClubEventRequest.ClubEventRequestBuilder distance() {
        LocalDateTime start = NOW.plus(Duration.ofDays(1));
        return ClubEventRequest.builder()
                .name("Thử thách 100 km tháng 11")
                .description("Chạy càng nhiều càng tốt trong tháng")
                .type(ClubEventType.DISTANCE_CHALLENGE)
                .startAt(start)
                .endAt(start.plus(Duration.ofDays(29)));
    }

    private static void login(String userId) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(userId, null, List.of()));
    }

    private static void assertErrorCode(Runnable action, ClubErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(expected);
    }
}
