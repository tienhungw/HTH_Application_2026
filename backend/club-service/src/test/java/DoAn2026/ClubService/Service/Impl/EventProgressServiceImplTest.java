package DoAn2026.ClubService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubEvent;
import DoAn2026.ClubService.Entity.ClubEventParticipant;
import DoAn2026.ClubService.Entity.ClubEventRun;
import DoAn2026.ClubService.Enums.ClubEventStatus;
import DoAn2026.ClubService.Enums.ClubEventType;
import DoAn2026.ClubService.Enums.ClubNotificationType;
import DoAn2026.ClubService.Event.ClubEventPublisher;
import DoAn2026.ClubService.Repository.ClubEventParticipantRepository;
import DoAn2026.ClubService.Repository.ClubEventRepository;
import DoAn2026.ClubService.Repository.ClubEventRunRepository;
import DoAn2026.ClubService.Repository.ClubMemberRepository;
import DoAn2026.ClubService.Repository.ClubRepository;
import DoAn2026.ClubService.Service.ClubUserCopyService;
import DoAn2026.Common.Enums.RunIntegrityStatus;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunCompletedPayload;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunIntegrityFlaggedPayload;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunIntegrityReviewedPayload;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Cộng buổi chạy vào sự kiện. Điều kiện chọn sự kiện (đã đăng, trong khung giờ, sau lúc tham gia) nằm trong
 * truy vấn findEligibleForRunForUpdate và được kiểm trên PostgreSQL thật; ở đây kiểm phần tính toán Java.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EventProgressServiceImplTest {

    private static final String USER = "dddddddd-0000-0000-0000-000000000003";
    private static final LocalDateTime START = TimeUtils.parse("2026-11-05T22:00:00Z");

    @Mock
    private ClubEventParticipantRepository participantRepository;
    @Mock
    private ClubEventRepository eventRepository;
    @Mock
    private ClubEventRunRepository runRepository;
    @Mock
    private ClubRepository clubRepository;
    @Mock
    private ClubMemberRepository memberRepository;
    @Mock
    private ClubUserCopyService userCopyService;
    @Mock
    private ClubEventPublisher eventPublisher;

    private EventProgressServiceImpl service;
    // Bảng club_event_runs giả: (eventId, runId) đã chèn
    private final Set<String> counted = new HashSet<>();

    @BeforeEach
    void setUp() {
        // EventRunReviewService, EventRunIntegrityNotifier đã gộp vào: thông báo kiểm tra qua ClubEventPublisher
        service = new EventProgressServiceImpl(participantRepository, eventRepository, runRepository,
                Clock.fixed(java.time.Instant.parse("2026-11-06T00:00:00Z"), ZoneOffset.UTC), null, userCopyService, null,
                clubRepository, memberRepository, eventPublisher);
        when(clubRepository.findById(any())).thenReturn(java.util.Optional.of(new Club()));
        when(userCopyService.summaries(any())).thenReturn(java.util.Map.of());
        when(runRepository.insertIgnoringDuplicate(any(), any(), any(), anyLong(), anyLong(), any(), any(), any(), any(),
                any(), any()))
                .thenAnswer(inv -> counted.add(inv.getArgument(0) + ":" + inv.getArgument(1)) ? 1 : 0);
    }

    @Test
    void sameRunDeliveredTwice_isCountedOnce() {
        ClubEvent event = event(ClubEventType.DISTANCE_CHALLENGE, null);
        ClubEventParticipant participant = eligible(event);
        RunCompletedPayload run = run(5200, Duration.ofMinutes(26));

        service.applyRun(run);
        service.applyRun(run);

        assertThat(participant.getTotalDistanceMeters()).isEqualTo(5200);
        assertThat(participant.getRunCount()).isEqualTo(1);
        assertThat(participant.getAchievedAt()).isEqualTo(run.getEndedAt());
    }

    @Test
    void pausedEvent_runEndingAfterPause_isNotCounted() {
        ClubEvent event = event(ClubEventType.DISTANCE_CHALLENGE, null);
        ClubEventParticipant participant = eligible(event);
        RunCompletedPayload run = run(5200, Duration.ofMinutes(26));
        event.setPausedAt(run.getEndedAt().minusMinutes(1));

        service.applyRun(run);

        assertThat(participant.getTotalDistanceMeters()).isZero();
        assertThat(participant.getRunCount()).isZero();
    }

    @Test
    void oneRun_countsForTwoEvents() {
        ClubEvent distance = event(ClubEventType.DISTANCE_CHALLENGE, null);
        ClubEvent fastest = event(ClubEventType.FASTEST_TIME, 5000);
        ClubEventParticipant a = participant(distance);
        ClubEventParticipant b = participant(fastest);
        when(participantRepository.findEligibleForRunForUpdate(eq(USER), any(), any())).thenReturn(List.of(a, b));
        when(eventRepository.findAllById(any())).thenReturn(List.of(distance, fastest));

        service.applyRun(run(5200, Duration.ofMinutes(26)));

        assertThat(a.getTotalDistanceMeters()).isEqualTo(5200);
        assertThat(b.getTotalDistanceMeters()).isEqualTo(5200);
        assertThat(b.getBestTimeSeconds()).isEqualTo(1500);
    }

    @Test
    void fastestTime_5_2kmIn26Minutes_estimates1500SecondsFor5km() {
        ClubEvent event = event(ClubEventType.FASTEST_TIME, 5000);
        ClubEventParticipant participant = eligible(event);
        RunCompletedPayload run = run(5200, Duration.ofMinutes(26));

        service.applyRun(run);

        assertThat(EventProgressServiceImpl.estimateSeconds(5200, 1560, 5000)).isEqualTo(1500);
        assertThat(participant.getBestTimeSeconds()).isEqualTo(1500);
        assertThat(participant.getBestTimeRunId()).isEqualTo(run.getRunId());
    }

    @Test
    void fastestTime_shorterThanTarget_addsTotalsButNoBest() {
        ClubEvent event = event(ClubEventType.FASTEST_TIME, 5000);
        ClubEventParticipant participant = eligible(event);

        service.applyRun(run(4800, Duration.ofMinutes(24)));

        assertThat(participant.getTotalDistanceMeters()).isEqualTo(4800);
        assertThat(participant.getRunCount()).isEqualTo(1);
        assertThat(participant.getBestTimeSeconds()).isNull();
        assertThat(participant.getAchievedAt()).isNull();
    }

    @Test
    void fastestTime_slowerRunKeepsEarlierBest() {
        ClubEvent event = event(ClubEventType.FASTEST_TIME, 5000);
        ClubEventParticipant participant = eligible(event);
        RunCompletedPayload fast = run(5000, Duration.ofMinutes(25));
        service.applyRun(fast);

        service.applyRun(run(5000, Duration.ofMinutes(25)));

        assertThat(participant.getBestTimeSeconds()).isEqualTo(1500);
        assertThat(participant.getBestTimeRunId()).isEqualTo(fast.getRunId());
        assertThat(participant.getRunCount()).isEqualTo(2);
    }

    @Test
    void speedOver30KmPerHour_isIgnored() {
        ClubEvent event = event(ClubEventType.DISTANCE_CHALLENGE, null);
        ClubEventParticipant participant = eligible(event);

        // 40 km trong 1 giờ
        service.applyRun(run(40_000, Duration.ofHours(1)));

        assertThat(participant.getTotalDistanceMeters()).isZero();
        verify(participantRepository, never()).findEligibleForRunForUpdate(any(), any(), any());
    }

    @Test
    void invalidRun_isIgnored() {
        RunCompletedPayload run = run(5000, Duration.ofMinutes(30));
        run.setEndedAt(run.getStartedAt());

        service.applyRun(run);

        verify(participantRepository, never()).findEligibleForRunForUpdate(any(), any(), any());
    }

    @Test
    void distanceChallenge_achievedAtIsLatestCountedRun() {
        ClubEventParticipant participant = ClubEventParticipant.builder().build();
        ClubEventRun later = ClubEventRun.builder().distanceMeters(1000).durationSeconds(300)
                .endedAt(TimeUtils.parse("2026-11-06T10:00:00Z")).build();
        ClubEventRun earlier = ClubEventRun.builder().distanceMeters(1000).durationSeconds(300)
                .endedAt(TimeUtils.parse("2026-11-05T10:00:00Z")).build();

        EventProgressServiceImpl.countRun(participant, later, ClubEventType.DISTANCE_CHALLENGE);
        // Buổi chạy cũ hơn tới muộn (Kafka giao không theo thứ tự): tổng hiện tại vẫn đạt lúc buổi muộn nhất kết thúc
        EventProgressServiceImpl.countRun(participant, earlier, ClubEventType.DISTANCE_CHALLENGE);

        assertThat(participant.getTotalDistanceMeters()).isEqualTo(2000);
        assertThat(participant.getAchievedAt()).isEqualTo(later.getEndedAt());
    }

    @Test
    void suspectedRun_isStillCounted_andLeadersAreNotified() {
        ClubEvent event = event(ClubEventType.DISTANCE_CHALLENGE, null);
        ClubEventParticipant participant = eligible(event);
        RunCompletedPayload run = run(5200, Duration.ofMinutes(26));
        run.setIntegrityStatus(RunIntegrityStatus.SUSPECTED);
        run.setIntegrityReasons(List.of("SUSTAINED_HIGH_SPEED"));

        service.applyRun(run);

        assertThat(participant.getTotalDistanceMeters()).isEqualTo(5200);
        verify(eventPublisher).notify(any(), eq(ClubNotificationType.EVENT_RUN_FLAGGED), any(), any(), any(),
                eq(event.getId().toString()), any());
    }

    @Test
    void confirmedCheat_removesRunFromEveryEvent_andRecomputes() {
        ClubEvent event = event(ClubEventType.DISTANCE_CHALLENGE, null);
        ClubEventParticipant participant = participant(event);
        participant.setTotalDistanceMeters(8200);
        participant.setRunCount(2);
        ClubEventRun cheat = eventRun(event, 5200, RunIntegrityStatus.SUSPECTED);
        ClubEventRun honest = eventRun(event, 3000, RunIntegrityStatus.CLEAN);
        when(runRepository.findByRunId(cheat.getRunId())).thenReturn(List.of(cheat));
        when(eventRepository.findById(event.getId())).thenReturn(java.util.Optional.of(event));
        when(participantRepository.findByEventIdAndUserId(event.getId(), USER)).thenReturn(java.util.Optional.of(participant));
        when(runRepository.findByEventIdAndUserIdOrderByStartedAtDesc(event.getId(), USER)).thenReturn(List.of(cheat, honest));

        service.applyIntegrityReviewed(RunIntegrityReviewedPayload.builder().runId(cheat.getRunId()).userId(USER)
                .previousStatus(RunIntegrityStatus.SUSPECTED).newStatus(RunIntegrityStatus.CONFIRMED_CHEAT).build());

        assertThat(cheat.isCounted()).isFalse();
        assertThat(participant.getTotalDistanceMeters()).isEqualTo(3000);
        assertThat(participant.getRunCount()).isEqualTo(1);
    }

    @Test
    void cleared_removesFlag_withoutRecompute() {
        ClubEvent event = event(ClubEventType.DISTANCE_CHALLENGE, null);
        ClubEventRun flagged = eventRun(event, 5200, RunIntegrityStatus.SUSPECTED);
        when(runRepository.findByRunId(flagged.getRunId())).thenReturn(List.of(flagged));

        service.applyIntegrityReviewed(RunIntegrityReviewedPayload.builder().runId(flagged.getRunId()).userId(USER)
                .previousStatus(RunIntegrityStatus.SUSPECTED).newStatus(RunIntegrityStatus.CLEARED).build());

        assertThat(flagged.isFlagged()).isFalse();
        assertThat(flagged.isCounted()).isTrue();
        verify(participantRepository, never()).findByEventIdAndUserId(any(), any());
    }

    @Test
    void lateFlag_marksCountedRunOnce() {
        ClubEvent event = event(ClubEventType.DISTANCE_CHALLENGE, null);
        ClubEventRun clean = eventRun(event, 5200, RunIntegrityStatus.CLEAN);
        when(runRepository.findByRunId(clean.getRunId())).thenReturn(List.of(clean));
        when(eventRepository.findById(event.getId())).thenReturn(java.util.Optional.of(event));
        RunIntegrityFlaggedPayload flag = RunIntegrityFlaggedPayload.builder().runId(clean.getRunId()).userId(USER)
                .reasons(List.of("IMPOSSIBLE_TRAVEL")).build();

        service.applyIntegrityFlagged(flag);
        service.applyIntegrityFlagged(flag);

        assertThat(clean.isFlagged()).isTrue();
        assertThat(clean.isCounted()).isTrue();
        verify(eventPublisher, org.mockito.Mockito.times(1)).notify(any(), eq(ClubNotificationType.EVENT_RUN_FLAGGED), any(),
                any(), any(), eq(event.getId().toString()), any());
    }

    private static ClubEventRun eventRun(ClubEvent event, long meters, RunIntegrityStatus status) {
        return ClubEventRun.builder().id(ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE)).eventId(event.getId()).runId(UUID.randomUUID().toString()).userId(USER)
                .distanceMeters(meters).durationSeconds(meters / 3).startedAt(START).endedAt(START.plusSeconds(meters / 3))
                .integrityStatus(status).integrityReasons(status == RunIntegrityStatus.CLEAN ? null : "SUSTAINED_HIGH_SPEED")
                .build();
    }

    private ClubEventParticipant eligible(ClubEvent event) {
        ClubEventParticipant participant = participant(event);
        when(participantRepository.findEligibleForRunForUpdate(eq(USER), any(), any())).thenReturn(List.of(participant));
        when(eventRepository.findAllById(any())).thenReturn(List.of(event));
        return participant;
    }

    private static ClubEventParticipant participant(ClubEvent event) {
        return ClubEventParticipant.builder().id(ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE)).eventId(event.getId()).userId(USER)
                .joinedAt(START.minus(Duration.ofDays(1))).build();
    }

    private static ClubEvent event(ClubEventType type, Integer target) {
        return ClubEvent.builder().id(UUID.randomUUID().toString()).name("Chạy 50 km tháng 11").type(type).targetDistanceMeters(target)
                .status(ClubEventStatus.PUBLISHED).startAt(START.minus(Duration.ofDays(2)))
                .endAt(START.plus(Duration.ofDays(2))).build();
    }

    private static RunCompletedPayload run(long meters, Duration duration) {
        return RunCompletedPayload.builder().runId(UUID.randomUUID().toString()).userId(USER).distanceMeters(meters)
                .durationSeconds(duration.getSeconds()).startedAt(START).endedAt(START.plus(duration)).build();
    }
}
