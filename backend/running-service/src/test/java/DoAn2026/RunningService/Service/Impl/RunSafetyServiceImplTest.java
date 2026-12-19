package DoAn2026.RunningService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Event.EventPublisher;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.RunningService.Dto.Response.SosResponse;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Entity.RunHeartRateAlert;
import DoAn2026.RunningService.Entity.SosRecord;
import DoAn2026.RunningService.Enums.AlertOutcome;
import DoAn2026.RunningService.Enums.AlertPhase;
import DoAn2026.RunningService.Enums.LocationSource;
import DoAn2026.RunningService.Enums.RunEventType;
import DoAn2026.RunningService.Enums.SosSource;
import DoAn2026.RunningService.Exception.RunningErrorCode;
import DoAn2026.RunningService.Job.HeartRateDeadlineJob;
import DoAn2026.RunningService.Repository.HeartRateAlertRepository;
import DoAn2026.RunningService.Repository.RunRepository;
import DoAn2026.RunningService.Repository.SosRecordRepository;
import DoAn2026.RunningService.Service.HeartRateState;
import DoAn2026.RunningService.Service.HeartRateStateStore;
import DoAn2026.RunningService.Service.RunRealtimePublisher;
import DoAn2026.RunningService.Service.RunSafetyService;
import DoAn2026.RunningService.TestRuns;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static DoAn2026.RunningService.TestRuns.T0;
import static DoAn2026.RunningService.TestRuns.USER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Ngưỡng 175 (26 tuổi). Mỗi mẫu cách nhau 2 giây; đồng hồ server chạy cùng giờ thiết bị.
 * Không có transaction thật: TransactionTemplate chạy thẳng, các việc "sau commit" chạy ngay.
 */
class RunSafetyServiceImplTest {

    private static final int HIGH = 185;
    private static final int NORMAL = 150;

    private final MutableClock clock = new MutableClock(T0);
    private final RunRepository runRepository = mock(RunRepository.class);
    private final HeartRateAlertRepository alertRepository = mock(HeartRateAlertRepository.class);
    private final HeartRateStateStore store = mock(HeartRateStateStore.class);
    // SOS tự động nay nằm trong cùng RunSafetyServiceImpl: kiểm tra qua bản ghi SOS được lưu
    private final SosRecordRepository sosRepository = mock(SosRecordRepository.class);
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final RunRealtimePublisher realtime = mock(RunRealtimePublisher.class);
    private final EventPublisher eventPublisher = mock(EventPublisher.class);
    private final Map<String, RunHeartRateAlert> alerts = new LinkedHashMap<>();
    private final Map<String, HeartRateState> states = new HashMap<>();
    private final Map<String, Long> deadlines = new HashMap<>();
    private RunSafetyServiceImpl monitor;
    private Run run;

    @BeforeEach
    void setUp() {
        run = TestRuns.loop(5000);
        run.setHrAlertThreshold((short) 175);
        run.setLastLat(20.93);
        run.setLastLng(105.70);
        when(runRepository.lockById(run.getId())).thenAnswer(inv -> Optional.of(run));
        when(runRepository.lockActive(USER)).thenAnswer(inv -> run.getStatus().isActive() ? Optional.of(run) : Optional.empty());
        // Kho trạng thái trong bộ nhớ thay cho Redis
        when(store.load(any())).thenAnswer(inv -> copy(states.computeIfAbsent(inv.getArgument(0),
                id -> HeartRateState.builder().runId((String) id).build())));
        when(store.peek(any())).thenAnswer(inv -> states.get(inv.getArgument(0)));
        org.mockito.Mockito.doAnswer(inv -> {
            HeartRateState s = inv.getArgument(0);
            states.put(s.getRunId(), copy(s));
            return null;
        }).when(store).save(any());
        // Mã chính ghi trong transaction (còn giữ khóa); ở đây không có transaction nên ghi ngay như save
        org.mockito.Mockito.doAnswer(inv -> {
            HeartRateState s = inv.getArgument(0);
            states.put(s.getRunId(), copy(s));
            return null;
        }).when(store).saveInTransaction(any());
        org.mockito.Mockito.doAnswer(inv -> deadlines.put(inv.getArgument(0), inv.getArgument(1)))
                .when(store).addDeadline(any(), org.mockito.ArgumentMatchers.anyLong());
        when(store.removeDeadline(any())).thenAnswer(inv -> deadlines.remove(inv.getArgument(0)) != null);
        // Bảng cảnh báo trong bộ nhớ, đóng có điều kiện như UPDATE ... WHERE outcome IS NULL
        when(alertRepository.saveAndFlush(any())).thenAnswer(inv -> {
            RunHeartRateAlert a = inv.getArgument(0);
            assertThat(alerts.values().stream().noneMatch(x -> x.getOutcome() == null)).as("one open alert").isTrue();
            alerts.put(a.getId(), a);
            return a;
        });
        when(alertRepository.findByIdAndRunIdAndOutcomeIsNull(any(), any())).thenAnswer(inv ->
                Optional.ofNullable(alerts.get(inv.getArgument(0))).filter(a -> a.getOutcome() == null));
        when(alertRepository.findFirstByRunIdAndOutcomeIsNull(any())).thenAnswer(inv ->
                alerts.values().stream().filter(a -> a.getOutcome() == null).findFirst());
        when(alertRepository.close(any(), any(), any())).thenAnswer(inv -> {
            RunHeartRateAlert a = alerts.get(inv.getArgument(0));
            if (a == null || a.getOutcome() != null) {
                return 0;
            }
            a.setOutcome(inv.getArgument(1));
            a.setEndedAt(inv.getArgument(2));
            return 1;
        });
        when(sosRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
        StaticMessageSource messages = new StaticMessageSource();
        messages.addMessage("running.sos.auto_heart_rate_note", Locale.forLanguageTag("vi"),
                "Tự động: nhịp tim cao, không phản hồi {0} lần cảnh báo");
        NewTransactionRunner direct = new NewTransactionRunner() {
            @Override
            public void run(Runnable action) {
                action.run();
            }
        };
        monitor = new RunSafetyServiceImpl(runRepository, alertRepository, store, realtime, eventPublisher,
                TestRuns.properties(), messages, direct, clock, sosRepository, redis);
    }

    private static HeartRateState copy(HeartRateState s) {
        return HeartRateState.builder().runId(s.getRunId()).phase(s.getPhase()).overSince(s.getOverSince())
                .lastSampleAt(s.getLastSampleAt()).alertId(s.getAlertId()).deadline(s.getDeadline()).until(s.getUntil())
                .misses(s.getMisses()).build();
    }

    // Gửi mẫu mỗi 2 giây trong [from, to] (giây kể từ T0)
    private void feed(int fromSecond, int toSecond, int bpm) {
        for (int s = fromSecond; s <= toSecond; s += 2) {
            clock.set(T0.plusSeconds(s));
            monitor.onSample(run.getId(), bpm, T0.plusSeconds(s));
        }
    }

    private HeartRateState state() {
        return states.get(run.getId());
    }

    private long openAlerts() {
        return alerts.values().stream().filter(a -> a.getOutcome() == null).count();
    }

    private RunHeartRateAlert openAlert() {
        return alerts.values().stream().filter(a -> a.getOutcome() == null).findFirst().orElseThrow();
    }

    // Hết hạn bấm "Tắt": tới deadline + ack-grace rồi job xử lý
    private void expire() {
        RunHeartRateAlert alert = openAlert();
        clock.set(alert.getDeadlineAt().plusSeconds(3));
        monitor.handleExpired(run.getId());
    }

    @Test
    void over18SecondsThenDrop_noAlert() {
        feed(0, 18, HIGH);
        feed(20, 30, NORMAL);
        assertThat(alerts).isEmpty();
        assertThat(state().getOverSince()).isNull();
    }

    @Test
    void over20SecondsContinuously_opensAlertAndPublishesHealthAlert() {
        feed(0, 20, HIGH);
        assertThat(openAlerts()).isEqualTo(1);
        RunHeartRateAlert alert = openAlert();
        assertThat(alert.getAttempt()).isEqualTo((short) 1);
        assertThat(alert.getDeadlineAt()).isEqualTo(T0.plusSeconds(30));
        assertThat(state().getPhase()).isEqualTo(AlertPhase.ALERTING);
        assertThat(deadlines).containsEntry(run.getId(), TimeUtils.toEpochMilli(T0.plusSeconds(30)));
        verify(eventPublisher).publishAfterCommit(eq(KafkaTopics.HEALTH_ALERT_RAISED), eq(USER.toString()), any());
        verify(realtime).eventAfterCommit(eq(USER), eq(RunEventType.HEART_RATE_ALERT_STARTED), eq(run.getId()), any(), any());
    }

    @Test
    void eightSecondGap_restartsCount() {
        feed(0, 10, HIGH);
        feed(18, 36, HIGH);                     // mất mẫu 10 → 18: đếm lại từ 18
        assertThat(alerts).isEmpty();
        feed(38, 38, HIGH);
        assertThat(openAlerts()).isEqualTo(1);
    }

    @Test
    void pausedRun_isStillMonitored() {
        run.pause(T0);
        feed(0, 20, HIGH);
        assertThat(openAlerts()).isEqualTo(1);
    }

    @Test
    void acknowledge_mutesForTwoMinutes_thenNeedsFull20SecondsAgain() {
        feed(0, 20, HIGH);
        String alertId = openAlert().getId();
        clock.set(T0.plusSeconds(25));
        var response = monitor.acknowledge(USER, alertId);
        assertThat(response.getOutcome()).isEqualTo(AlertOutcome.ACKNOWLEDGED);
        assertThat(response.getMutedUntil()).isEqualTo(T0.plusSeconds(145));
        assertThat(state().getPhase()).isEqualTo(AlertPhase.MUTED);
        assertThat(state().getMisses()).isZero();
        assertThat(deadlines).isEmpty();
        feed(26, 144, HIGH);                    // trong 2 phút: không cảnh báo
        assertThat(alerts).hasSize(1);
        feed(146, 164, HIGH);                   // hết tạm ngừng lúc 145: phải vượt lại đủ 20 giây
        assertThat(alerts).hasSize(1);
        feed(166, 166, HIGH);
        assertThat(alerts).hasSize(2);
    }

    @Test
    void acknowledgeAfterDeadlinePlusGrace_isRejected() {
        feed(0, 20, HIGH);
        String alertId = openAlert().getId();
        clock.set(T0.plusSeconds(34));          // deadline 30 + grace 3 < 34
        assertThatThrownBy(() -> monitor.acknowledge(USER, alertId))
                .isInstanceOfSatisfying(AppException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(RunningErrorCode.ALERT_NOT_ACTIVE));
        clock.set(T0.plusSeconds(32));          // trong grace vẫn nhận
        assertThat(monitor.acknowledge(USER, alertId).getOutcome()).isEqualTo(AlertOutcome.ACKNOWLEDGED);
    }

    @Test
    void miss_cooldownOneMinute_thenAlertsAgain() {
        feed(0, 20, HIGH);
        expire();                               // lúc 33
        assertThat(alerts.values().iterator().next().getOutcome()).isEqualTo(AlertOutcome.MISSED);
        assertThat(state().getPhase()).isEqualTo(AlertPhase.COOLDOWN);
        assertThat(state().getMisses()).isEqualTo(1);
        verify(realtime).eventAfterCommit(eq(USER), eq(RunEventType.HEART_RATE_ALERT_ENDED), eq(run.getId()), any(), any());
        feed(34, 92, HIGH);                     // cooldown tới 93
        assertThat(alerts).hasSize(1);
        feed(94, 114, HIGH);
        assertThat(alerts).hasSize(2);
        assertThat(openAlert().getAttempt()).isEqualTo((short) 2);
    }

    @Test
    void fiveMissesInARow_sendExactlyOneAutomaticSos() {
        int t = 0;
        for (int attempt = 1; attempt <= 5; attempt++) {
            feed(t, t + 20, HIGH);
            assertThat(openAlert().getAttempt()).isEqualTo((short) attempt);
            expire();
            t = (int) (TimeUtils.toEpochSecond(TimeUtils.now(clock)) - TimeUtils.toEpochSecond(T0)) + 62;  // sau cooldown 1 phút
        }
        ArgumentCaptor<SosRecord> sos = ArgumentCaptor.forClass(SosRecord.class);
        verify(sosRepository, times(1)).save(sos.capture());
        assertThat(sos.getValue().getSource()).isEqualTo(SosSource.AUTO_HEART_RATE);
        assertThat(sos.getValue().getRunId()).isEqualTo(run.getId());
        assertThat(sos.getValue().getNote()).isEqualTo("Tự động: nhịp tim cao, không phản hồi 5 lần cảnh báo");
        assertThat(state().getPhase()).isEqualTo(AlertPhase.SOS_SENT);
        verify(realtime).eventAfterCommit(eq(USER), eq(RunEventType.SOS_SENT), eq(run.getId()), any(), any());
        feed(t, t + 60, HIGH);                  // đã gửi SOS: không cảnh báo nữa
        assertThat(alerts).hasSize(5);
        verify(sosRepository, times(1)).save(any());
    }

    @Test
    void threeMissesThenAcknowledge_resetsCounter() {
        int t = 0;
        for (int attempt = 1; attempt <= 3; attempt++) {
            feed(t, t + 20, HIGH);
            expire();
            t = (int) (TimeUtils.toEpochSecond(TimeUtils.now(clock)) - TimeUtils.toEpochSecond(T0)) + 62;
        }
        feed(t, t + 20, HIGH);
        assertThat(openAlert().getAttempt()).isEqualTo((short) 4);
        monitor.acknowledge(USER, openAlert().getId());
        assertThat(state().getMisses()).isZero();
        feed(t + 22 + 122, t + 22 + 142, HIGH);  // sau 2 phút tạm ngừng, cảnh báo lại từ lần 1
        assertThat(openAlert().getAttempt()).isEqualTo((short) 1);
        verify(sosRepository, never()).save(any());
    }

    @Test
    void handleExpired_twiceForSameAlert_countsOneMiss() {
        feed(0, 20, HIGH);
        expire();
        monitor.handleExpired(run.getId());
        assertThat(state().getMisses()).isEqualTo(1);
        verify(realtime, times(1)).eventAfterCommit(eq(USER), eq(RunEventType.HEART_RATE_ALERT_ENDED), any(), any(), any());
    }

    @Test
    void deadlineJob_parallelSweeps_processOnlyOnce() {
        HeartRateStateStore jobStore = mock(HeartRateStateStore.class);
        RunSafetyServiceImpl jobMonitor = mock(RunSafetyServiceImpl.class);
        String runId = UUID.randomUUID().toString();
        when(jobStore.dueDeadlines(org.mockito.ArgumentMatchers.anyLong())).thenReturn(java.util.Set.of(runId.toString()));
        // ZREM: lần quét đầu xóa được, lần quét thứ hai (song song) không còn gì để xóa
        when(jobStore.removeDeadline(runId)).thenReturn(true, false);
        HeartRateDeadlineJob job = new HeartRateDeadlineJob(jobStore, alertRepository, jobMonitor, TestRuns.properties(),
                Clock.fixed(TimeUtils.toInstant(T0), ZoneOffset.UTC));
        job.sweep();
        job.sweep();
        verify(jobMonitor, times(1)).handleExpired(runId);
    }

    static class MutableClock extends Clock {
        private LocalDateTime now;

        MutableClock(LocalDateTime now) {
            this.now = now;
        }

        void set(LocalDateTime instant) {
            this.now = instant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public java.time.Instant instant() {
            return TimeUtils.toInstant(now);
        }
    }
}
