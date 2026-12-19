package DoAn2026.RunningService.Entity;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Exception.AppException;
import DoAn2026.RunningService.Enums.FinishReason;
import DoAn2026.RunningService.Enums.RunStatus;
import DoAn2026.RunningService.Exception.RunningErrorCode;
import DoAn2026.RunningService.TestRuns;
import org.junit.jupiter.api.Test;
import org.springframework.context.MessageSourceResolvable;

import java.time.Duration;
import java.time.LocalDateTime;

import static DoAn2026.RunningService.TestRuns.T0;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RunStateMachineTest {

    @Test
    void activeDuration_excludesPausedTime() {
        Run run = TestRuns.loop(5000);
        run.pause(T0.plusSeconds(600));                 // chạy 10 phút
        assertThat(run.activeDuration(T0.plusSeconds(1500))).isEqualTo(Duration.ofSeconds(600));
        run.resume(T0.plusSeconds(1800));               // tạm dừng 20 phút
        assertThat(run.activeDuration(T0.plusSeconds(2100))).isEqualTo(Duration.ofSeconds(900));
        run.finish(FinishReason.MANUAL, T0.plusSeconds(2400));
        assertThat(run.getStatus()).isEqualTo(RunStatus.FINISHED);
        assertThat(run.getActiveDurationMs()).isEqualTo(1_200_000);
        assertThat(run.getLastResumedAt()).isNull();
        assertThat(run.activeDuration(T0.plusSeconds(9999))).isEqualTo(Duration.ofSeconds(1200));
    }

    @Test
    void pause_finishedRun_isRejected() {
        Run run = TestRuns.loop(5000);
        run.finish(FinishReason.MANUAL, T0.plusSeconds(60));
        assertThatThrownBy(() -> run.pause(T0.plusSeconds(61)))
                .isInstanceOfSatisfying(AppException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(RunningErrorCode.INVALID_RUN_TRANSITION);
                    assertThat(((MessageSourceResolvable) e.getArgs()[0]).getCodes()).contains("running.action.pause");
                    assertThat(((MessageSourceResolvable) e.getArgs()[1]).getCodes()).contains("running.status.finished");
                });
    }

    @Test
    void resume_whileRunning_isRejected() {
        Run run = TestRuns.loop(5000);
        assertThatThrownBy(() -> run.resume(T0.plusSeconds(10))).isInstanceOf(AppException.class);
    }

    @Test
    void discard_fromPaused_keepsNoFinishData() {
        Run run = TestRuns.loop(5000);
        run.pause(T0.plusSeconds(30));
        run.discard(T0.plusSeconds(40));
        assertThat(run.getStatus()).isEqualTo(RunStatus.DISCARDED);
        assertThat(run.getFinishedAt()).isNull();
        assertThat(run.getLastResumedAt()).isNull();
        assertThatThrownBy(() -> run.finish(FinishReason.MANUAL, T0.plusSeconds(50))).isInstanceOf(AppException.class);
    }

    @Test
    void clockGoingBackwards_doesNotReduceDuration() {
        Run run = TestRuns.loop(5000);
        run.pause(T0.minusSeconds(5));
        assertThat(run.getActiveDurationMs()).isZero();
        assertThat(run.activeDuration(TimeUtils.EPOCH)).isEqualTo(Duration.ZERO);
    }
}
