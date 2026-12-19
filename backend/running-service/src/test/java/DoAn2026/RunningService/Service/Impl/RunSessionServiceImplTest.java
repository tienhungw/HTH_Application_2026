package DoAn2026.RunningService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Event.EventPublisher;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunCompletedPayload;
import DoAn2026.RunningService.Client.DeviceClient;
import DoAn2026.RunningService.Client.DeviceSessionReleaser;
import DoAn2026.RunningService.Client.RouteClient;
import DoAn2026.RunningService.Client.UserClient;
import DoAn2026.RunningService.Dto.Response.RunSummaryResponse;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Entity.RunSplit;
import DoAn2026.RunningService.Entity.RunTrackPoint;
import DoAn2026.RunningService.Enums.FinishReason;
import DoAn2026.RunningService.Enums.RunStatus;
import DoAn2026.RunningService.Repository.RunHeartRateSeriesRepository;
import DoAn2026.RunningService.Repository.RunRepository;
import DoAn2026.RunningService.Repository.RunSplitRepository;
import DoAn2026.RunningService.Repository.RunStatusLogRepository;
import DoAn2026.RunningService.Repository.RunTrackPointRepository;
import DoAn2026.RunningService.Repository.SosRecordRepository;
import DoAn2026.RunningService.Service.LiveRunStore;
import DoAn2026.RunningService.Service.RunIntegrityService;
import DoAn2026.RunningService.Service.RunRealtimePublisher;
import DoAn2026.RunningService.Service.RunSafetyService;
import DoAn2026.RunningService.TestRuns;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static DoAn2026.RunningService.TestRuns.T0;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RunSessionServiceImplTest {

    private final RunRepository runRepository = mock(RunRepository.class);
    private final RunTrackPointRepository pointRepository = mock(RunTrackPointRepository.class);
    private final RunSplitRepository splitRepository = mock(RunSplitRepository.class);
    private final EventPublisher eventPublisher = mock(EventPublisher.class);
    private final LiveRunStore liveStore = mock(LiveRunStore.class);
    private final DeviceSessionReleaser deviceSessions = mock(DeviceSessionReleaser.class);
    private final RunIntegrityService integrityService = mock(RunIntegrityService.class);
    // Phần kết thúc buổi chạy của RunSessionServiceImpl (trước là RunLifecycleServiceImpl)
    private final RunSessionServiceImpl service = new RunSessionServiceImpl(runRepository, pointRepository,
            mock(DeviceClient.class), deviceSessions, mock(UserClient.class), mock(RouteClient.class), liveStore,
            mock(RunSafetyService.class), mock(RunRealtimePublisher.class), TestRuns.properties(),
            mock(TransactionTemplate.class), Clock.fixed(TimeUtils.toInstant(T0), ZoneOffset.UTC), splitRepository,
            mock(RunStatusLogRepository.class), mock(SosRecordRepository.class), integrityService, eventPublisher,
            TestRuns.noTrackBuffer(), mock(RunHeartRateSeriesRepository.class));

    // Điểm được chấp nhận đều nhau: mỗi `step` mét trong `seconds` giây
    private static List<RunTrackPoint> evenPoints(Run run, double totalM, double stepM, double secondsPerStep) {
        List<RunTrackPoint> points = new ArrayList<>();
        int steps = (int) Math.round(totalM / stepM);
        for (int i = 0; i <= steps; i++) {
            points.add(RunTrackPoint.builder().runId(run.getId()).segmentIndex(0)
                    .recordedAt(T0.plus(Math.round(i * secondsPerStep * 1000), java.time.temporal.ChronoUnit.MILLIS))
                    .receivedAt(T0).latitude(TestRuns.north(i * stepM)).longitude(TestRuns.LNG)
                    .accepted(true).heartRate((short) 140).cumulativeM(i * stepM).build());
        }
        return points;
    }

    @Test
    void shortRun_isNotCounted_andDoesNotPublish() {
        Run run = TestRuns.loop(3000);
        run.setDistanceM(80);
        when(pointRepository.findByRunIdOrderByRecordedAtAscIdAsc(run.getId())).thenReturn(evenPoints(run, 80, 10, 4));

        RunSummaryResponse summary = service.finishBySystem(run, FinishReason.MANUAL, T0.plusSeconds(120));

        assertThat(summary.isCounted()).isFalse();
        assertThat(summary.getStatus()).isEqualTo(RunStatus.FINISHED);
        verify(eventPublisher, never()).publishAfterCommit(anyString(), anyString(), any());
        verify(runRepository).writeTrackGeometry(eq(run.getId()), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void longRun_hasSplits_andPublishesActiveDuration() {
        Run run = TestRuns.loop(3000);
        run.setDistanceM(2500);
        // 2.5 km, 10 m mỗi 3.6 giây (10 km/h): mỗi km 360 giây
        when(pointRepository.findByRunIdOrderByRecordedAtAscIdAsc(run.getId())).thenReturn(evenPoints(run, 2500, 10, 3.6));
        run.pause(T0.plusSeconds(900));
        run.resume(T0.plusSeconds(1500));               // 10 phút tạm dừng không tính

        service.finishBySystem(run, FinishReason.MANUAL, T0.plusSeconds(1600));

        ArgumentCaptor<List<RunSplit>> splits = ArgumentCaptor.forClass(List.class);
        verify(splitRepository).saveAll(splits.capture());
        assertThat(splits.getValue()).hasSize(2);
        assertThat(splits.getValue().get(0).getDurationSeconds()).isEqualTo(360);
        assertThat(splits.getValue().get(1).getKmIndex()).isEqualTo((short) 2);
        assertThat(splits.getValue().get(1).getAverageHeartRate()).isEqualTo((short) 140);

        ArgumentCaptor<RunCompletedPayload> payload = ArgumentCaptor.forClass(RunCompletedPayload.class);
        verify(eventPublisher).publishAfterCommit(eq(KafkaTopics.RUN_COMPLETED), eq(TestRuns.USER.toString()),
                payload.capture());
        assertThat(payload.getValue().getDurationSeconds()).isEqualTo(1000);   // 900 + 100 giây chạy
        assertThat(payload.getValue().getDistanceMeters()).isEqualTo(2500);
        assertThat(payload.getValue().getEndedAt()).isEqualTo(T0.plusSeconds(1600));
        assertThat(run.getCounted()).isTrue();
        assertThat(run.getCompletionRatio()).isEqualByComparingTo("0.8333");
    }

    @Test
    void accountDeleted_neverPublishes() {
        Run run = TestRuns.loop(3000);
        run.setDistanceM(2500);
        when(pointRepository.findByRunIdOrderByRecordedAtAscIdAsc(run.getId())).thenReturn(List.of());
        service.finishBySystem(run, FinishReason.ACCOUNT_DELETED, T0.plusSeconds(1000));
        verify(eventPublisher, never()).publishAfterCommit(anyString(), anyString(), any());
        verify(splitRepository).saveAll(anyList());
        assertThat(run.getFinishedAt()).isEqualTo(TimeUtils.parse("2026-11-01T00:16:40Z"));
        // Xóa tài khoản giữa buổi chạy cũng trả thiết bị
        verify(deviceSessions).releaseAfterCommit(run.getDeviceId(), run.getId());
    }

    @Test
    void everyFinishReason_releasesDevice() {
        for (FinishReason reason : FinishReason.values()) {
            Run run = TestRuns.loop(3000);
            run.setDistanceM(500);
            when(pointRepository.findByRunIdOrderByRecordedAtAscIdAsc(run.getId())).thenReturn(List.of());
            service.finishBySystem(run, reason, T0.plusSeconds(600));
            verify(deviceSessions).releaseAfterCommit(run.getDeviceId(), run.getId());
        }
    }
}
