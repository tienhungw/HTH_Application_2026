package DoAn2026.RunningService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Event.EventPublisher;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Entity.RunHeartRateAlert;
import DoAn2026.RunningService.Entity.SosRecord;
import DoAn2026.RunningService.Enums.AlertOutcome;
import DoAn2026.RunningService.Enums.AlertPhase;
import DoAn2026.RunningService.Enums.SosSource;
import DoAn2026.RunningService.FakeRedis;
import DoAn2026.RunningService.LockingDatabase;
import DoAn2026.RunningService.Repository.HeartRateAlertRepository;
import DoAn2026.RunningService.Repository.RunRepository;
import DoAn2026.RunningService.Repository.SosRecordRepository;
import DoAn2026.RunningService.Service.HeartRateState;
import DoAn2026.RunningService.Service.HeartRateStateStore;
import DoAn2026.RunningService.Service.RunRealtimePublisher;
import DoAn2026.RunningService.TestRuns;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Lỗi "cảnh báo nhịp tim kẹt ALERTING": trạng thái Redis đọc trong khóa dòng runs nhưng ghi sau commit (sau khi khóa
 * nhả), nên một mẫu nhịp tim chen vào đúng lúc ghi đè trạng thái cũ lên trạng thái mới. Khóa dòng là PostgreSQL thật
 * ({@link LockingDatabase}); Redis là {@link FakeRedis}; bảng cảnh báo, SOS ở bộ nhớ. Trình tự ép bằng
 * {@link TwoThreadRace}, không dùng sleep.
 */
class HeartRateAlertRaceTest {

    private static final LockingDatabase DB = new LockingDatabase();
    private static final int HIGH = 190;

    private final RunSafetyServiceImplTest.MutableClock clock = new RunSafetyServiceImplTest.MutableClock(T0);
    private final FakeRedis redis = new FakeRedis();
    private final RunRepository runRepository = mock(RunRepository.class);
    private final HeartRateAlertRepository alertRepository = mock(HeartRateAlertRepository.class);
    private final SosRecordRepository sosRepository = mock(SosRecordRepository.class);
    private final Map<String, RunHeartRateAlert> alerts = Collections.synchronizedMap(new LinkedHashMap<>());
    private final List<SosRecord> sosRecords = Collections.synchronizedList(new ArrayList<>());
    private final RunningProperties properties = TestRuns.properties();
    private final TwoThreadRace race = new TwoThreadRace();
    private HeartRateStateStore store;
    private RunSafetyServiceImpl monitor;
    private Run run;

    @AfterAll
    static void stop() throws Exception {
        DB.close();
    }

    @BeforeEach
    void setUp() {
        run = TestRuns.loop(5000);
        run.setHrAlertThreshold((short) 175);
        DB.insertRun(run.getId());
        when(runRepository.lockById(run.getId())).thenAnswer(inv -> {
            DB.lock(run.getId());
            race.afterLock();
            return Optional.of(run).filter(r -> r.getStatus().isActive());
        });
        when(runRepository.lockActive(USER)).thenAnswer(inv -> {
            DB.lock(run.getId());
            race.afterLock();
            return Optional.of(run).filter(r -> r.getStatus().isActive());
        });
        when(alertRepository.saveAndFlush(any())).thenAnswer(inv -> {
            RunHeartRateAlert a = inv.getArgument(0);
            alerts.put(a.getId(), a);
            return a;
        });
        when(alertRepository.findByIdAndRunIdAndOutcomeIsNull(any(), any())).thenAnswer(inv ->
                Optional.ofNullable(alerts.get(inv.getArgument(0))).filter(a -> a.getOutcome() == null));
        when(alertRepository.findFirstByRunIdAndOutcomeIsNull(any())).thenAnswer(inv -> open());
        when(alertRepository.findTop20ByRunIdOrderByStartedAtDesc(any())).thenAnswer(inv -> {
            List<RunHeartRateAlert> all;
            synchronized (alerts) {
                all = new ArrayList<>(alerts.values());
            }
            all.sort(Comparator.comparing(RunHeartRateAlert::getStartedAt).reversed());
            return all;
        });
        when(alertRepository.close(any(), any(), any())).thenAnswer(inv -> {
            RunHeartRateAlert a = alerts.get(inv.getArgument(0));
            if (a == null || a.getOutcome() != null) {
                return 0;
            }
            a.setOutcome(inv.getArgument(1));
            a.setEndedAt(inv.getArgument(2));
            return 1;
        });
        when(sosRepository.save(any())).thenAnswer(inv -> {
            sosRecords.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
        when(sosRepository.existsByRunIdAndSource(anyString(), any())).thenAnswer(inv -> sosRecords.stream()
                .anyMatch(s -> s.getRunId().equals(inv.getArgument(0)) && s.getSource() == inv.getArgument(1)));

        // Kho trạng thái thật trên FakeRedis, thêm điểm móc cho TwoThreadRace quanh lần đọc / ghi
        store = new HeartRateStateStore(redis.template(), properties, alertRepository, sosRepository) {
            @Override
            public HeartRateState load(String runId) {
                HeartRateState state = super.load(runId);
                race.afterLoad();
                return state;
            }

            @Override
            public void save(HeartRateState state) {
                race.beforeSave();
                super.save(state);
                race.afterSave();
            }
        };
        NewTransactionRunner newTransaction = new NewTransactionRunner(DB.transactionManager()) {
            @Override
            public void run(Runnable action) {
                super.run(() -> {
                    race.atTransactionStart();
                    action.run();
                });
            }
        };
        StaticMessageSource messages = new StaticMessageSource();
        messages.addMessage("running.sos.auto_heart_rate_note", Locale.forLanguageTag("vi"),
                "Tự động: nhịp tim cao, không phản hồi {0} lần cảnh báo");
        monitor = new RunSafetyServiceImpl(runRepository, alertRepository, store, mock(RunRealtimePublisher.class),
                mock(EventPublisher.class), properties, messages, newTransaction, clock, sosRepository, redis.template());
    }

    private Optional<RunHeartRateAlert> open() {
        synchronized (alerts) {
            return alerts.values().stream().filter(a -> a.getOutcome() == null).findFirst();
        }
    }

    // Các lần bỏ lỡ trước (đã đóng MISSED) và một cảnh báo đang mở, hạn = startedAt + 10 giây
    private RunHeartRateAlert seedAlerting(int previousMisses, LocalDateTime startedAt) {
        for (int i = 0; i < previousMisses; i++) {
            LocalDateTime at = startedAt.minusSeconds(120L * (previousMisses - i));
            RunHeartRateAlert missed = RunHeartRateAlert.builder().id(UUID.randomUUID().toString())
                    .runId(run.getId()).userId(USER).attempt((short) (i + 1)).heartRate((short) HIGH)
                    .threshold((short) 175).startedAt(at).deadlineAt(at.plusSeconds(10)).outcome(AlertOutcome.MISSED)
                    .endedAt(at.plusSeconds(13)).build();
            alerts.put(missed.getId(), missed);
        }
        RunHeartRateAlert alert = RunHeartRateAlert.builder().id(UUID.randomUUID().toString()).runId(run.getId())
                .userId(USER).attempt((short) (previousMisses + 1)).heartRate((short) HIGH).threshold((short) 175)
                .startedAt(startedAt).deadlineAt(startedAt.plusSeconds(10)).build();
        alerts.put(alert.getId(), alert);
        store.save(HeartRateState.builder().runId(run.getId()).phase(AlertPhase.ALERTING).misses(previousMisses)
                .alertId(alert.getId()).deadline(TimeUtils.toEpochMilli(alert.getDeadlineAt()))
                .lastSampleAt(TimeUtils.toEpochMilli(startedAt)).build());
        return alert;
    }

    private HeartRateState redisState() {
        return store.peek(run.getId());
    }

    @Test
    void sampleDuringExpiry_doesNotOverwriteCooldown() throws Exception {
        seedAlerting(0, T0);
        clock.set(T0.plusSeconds(14));                  // quá hạn 10 giây + 3 giây trễ mạng

        race.run(() -> monitor.handleExpired(run.getId()),
                () -> monitor.onSample(run.getId(), HIGH, T0.plusSeconds(14)));

        HeartRateState state = redisState();
        assertThat(state.getPhase()).as("lệnh Redis: %s", redis.commands()).isEqualTo(AlertPhase.COOLDOWN);
        assertThat(state.getMisses()).isEqualTo(1);
        assertThat(state.getAlertId()).isNull();
        assertThat(state.getUntil()).isEqualTo(TimeUtils.toEpochMilli(T0.plusSeconds(14 + 60)));
    }

    @Test
    void sampleDuringAcknowledge_doesNotOverwriteMuted() throws Exception {
        RunHeartRateAlert alert = seedAlerting(0, T0);
        clock.set(T0.plusSeconds(8));                   // còn trong hạn bấm "Tắt"

        race.run(() -> DB.requiresNew().executeWithoutResult(tx -> {
                    // như proxy @Transactional của acknowledge
                    race.atTransactionStart();
                    monitor.acknowledge(USER, alert.getId());
                }),
                () -> monitor.onSample(run.getId(), HIGH, T0.plusSeconds(8)));

        HeartRateState state = redisState();
        assertThat(state.getPhase()).as("lệnh Redis: %s", redis.commands()).isEqualTo(AlertPhase.MUTED);
        assertThat(state.getMisses()).isZero();
        assertThat(state.getUntil()).isEqualTo(TimeUtils.toEpochMilli(T0.plusSeconds(8 + 120)));
        assertThat(alerts.get(alert.getId()).getOutcome()).isEqualTo(AlertOutcome.ACKNOWLEDGED);
    }

    @Test
    void sampleDuringLastMiss_keepsSosSent_andSosIsSentOnce() throws Exception {
        int previous = properties.getHeartRate().getMaxConsecutiveMisses() - 1;
        seedAlerting(previous, T0);
        clock.set(T0.plusSeconds(14));

        race.run(() -> monitor.handleExpired(run.getId()),
                () -> monitor.onSample(run.getId(), HIGH, T0.plusSeconds(14)));

        assertThat(redisState().getPhase()).as("lệnh Redis: %s", redis.commands()).isEqualTo(AlertPhase.SOS_SENT);
        // Nhịp tim vẫn cao thêm 5 phút và job vẫn quét: không mở cảnh báo mới, không gửi SOS lần hai
        for (int s = 16; s <= 316; s += 10) {
            clock.set(T0.plusSeconds(s));
            monitor.onSample(run.getId(), HIGH, T0.plusSeconds(s));
            monitor.handleExpired(run.getId());
        }
        assertThat(sosRecords).hasSize(1);
        assertThat(sosRecords.get(0).getSource()).isEqualTo(SosSource.AUTO_HEART_RATE);
        assertThat(open()).isEmpty();
        assertThat(redisState().getPhase()).isEqualTo(AlertPhase.SOS_SENT);
        assertThat(redis.hash(RedisKeys.runningHeartRate(run.getId()))).containsEntry("phase", "SOS_SENT");
    }

    // ---------- Rollback: Redis không được lệch database ----------

    @Test
    void rollbackAfterInTransactionSave_deletesKey_andNextLoadRebuildsFromDatabase() {
        RunHeartRateAlert missed = RunHeartRateAlert.builder().id(UUID.randomUUID().toString()).runId(run.getId())
                .userId(USER).attempt((short) 1).heartRate((short) HIGH).threshold((short) 175).startedAt(T0)
                .deadlineAt(T0.plusSeconds(10)).outcome(AlertOutcome.MISSED).endedAt(T0.plusSeconds(13)).build();
        alerts.put(missed.getId(), missed);
        String key = RedisKeys.runningHeartRate(run.getId());

        assertThatThrownBy(() -> DB.requiresNew().executeWithoutResult(tx -> {
            store.saveInTransaction(HeartRateState.builder().runId(run.getId()).phase(AlertPhase.MUTED)
                    .until(TimeUtils.toEpochMilli(T0.plusSeconds(500))).build());
            // đã ghi ngay khi còn trong transaction (còn giữ khóa)
            assertThat(redis.hash(key)).containsEntry("phase", "MUTED");
            throw new IllegalStateException("lỗi database sau khi ghi Redis");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(redis.exists(key)).as("rollback xóa key").isFalse();
        HeartRateState rebuilt = store.load(run.getId());
        assertThat(rebuilt.getPhase()).isEqualTo(AlertPhase.COOLDOWN);
        assertThat(rebuilt.getMisses()).isEqualTo(1);
        assertThat(rebuilt.getUntil()).isEqualTo(TimeUtils.toEpochMilli(T0.plusSeconds(13 + 60)));
    }

    @Test
    void commit_keepsInTransactionSave() {
        DB.requiresNew().executeWithoutResult(tx -> store.saveInTransaction(HeartRateState.builder()
                .runId(run.getId()).phase(AlertPhase.MUTED).until(TimeUtils.toEpochMilli(T0.plusSeconds(500))).build()));
        assertThat(redisState().getPhase()).isEqualTo(AlertPhase.MUTED);
        // một khối MULTI/EXEC
        assertThat(redis.commands()).filteredOn(c -> c.endsWith("MULTI") || c.endsWith("EXEC")).hasSize(2);
    }

    // ---------- Lưới an toàn: Redis kẹt ALERTING ----------

    // Mẫu cao mỗi 2 giây trong [from, to] (giây kể từ T0), mỗi mẫu một transaction như thật
    private void feed(int from, int to) {
        for (int s = from; s <= to; s += 2) {
            clock.set(T0.plusSeconds(s));
            monitor.onSample(run.getId(), HIGH, T0.plusSeconds(s));
        }
    }

    @Test
    void stuckAlertingForClosedAlert_isRebuilt_andAlertsContinueToAutomaticSos() {
        properties.getHeartRate().setMaxConsecutiveMisses(3);
        // Trạng thái kẹt như lỗi cũ để lại: Redis ALERTING cho cảnh báo đã đóng MISSED, sorted set không còn hạn
        RunHeartRateAlert closed = seedAlerting(0, T0);
        closed.setOutcome(AlertOutcome.MISSED);
        closed.setEndedAt(T0.plusSeconds(13));
        assertThat(redis.zsetMembers(RedisKeys.runningAlertDeadlines())).isEmpty();

        feed(80, 80);                                    // cooldown (13 + 60 = 73) đã hết
        assertThat(redisState().getPhase()).isEqualTo(AlertPhase.MONITORING);
        assertThat(redisState().getMisses()).isEqualTo(1);

        int t = 80;
        for (int attempt = 2; attempt <= 3; attempt++) {
            feed(t + 2, t + 20);                         // vượt ngưỡng đủ 20 giây
            RunHeartRateAlert alert = open().orElseThrow();
            assertThat(alert.getAttempt()).isEqualTo((short) attempt);
            assertThat(redis.zsetMembers(RedisKeys.runningAlertDeadlines())).containsExactly(run.getId());
            clock.set(alert.getDeadlineAt().plusSeconds(3));
            monitor.handleExpired(run.getId());          // như HeartRateDeadlineJob
            t = (int) (TimeUtils.toEpochSecond(alert.getDeadlineAt().plusSeconds(3)) - TimeUtils.toEpochSecond(T0)) + 60;
            feed(t, t);                                  // hết cooldown
        }
        assertThat(sosRecords).hasSize(1);
        assertThat(redisState().getPhase()).isEqualTo(AlertPhase.SOS_SENT);
    }

    @Test
    void overdueAlertStillOpen_isHandedBackToDeadlineJob() {
        RunHeartRateAlert alert = seedAlerting(0, T0);
        redis.template().opsForZSet().remove(RedisKeys.runningAlertDeadlines(), run.getId());

        feed(14, 14);                                    // 14 ≤ 10 + 3 + 2: chưa coi là bất thường
        verify(alertRepository, never()).findByIdAndRunIdAndOutcomeIsNull(any(), any());
        assertThat(redis.zsetMembers(RedisKeys.runningAlertDeadlines())).isEmpty();

        feed(16, 16);                                    // quá hạn thêm > 2 giây: đối chiếu database
        assertThat(redisState().getPhase()).isEqualTo(AlertPhase.ALERTING);
        assertThat(redis.zsetMembers(RedisKeys.runningAlertDeadlines())).containsExactly(run.getId());
        monitor.handleExpired(run.getId());
        assertThat(alerts.get(alert.getId()).getOutcome()).isEqualTo(AlertOutcome.MISSED);
        assertThat(redisState().getPhase()).isEqualTo(AlertPhase.COOLDOWN);
    }
}
