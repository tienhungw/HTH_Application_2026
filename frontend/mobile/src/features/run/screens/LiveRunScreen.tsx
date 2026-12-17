import { useCallback, useEffect, useState } from 'react';
import { BackHandler, Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { router, useFocusEffect } from 'expo-router';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useKeepAwake } from 'expo-keep-awake';
import { ImpactFeedbackStyle, impactAsync } from 'expo-haptics';
import { useTranslation } from 'react-i18next';
import { Dialog, Text, toast } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { useScreenPolling } from '@/features/device';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { createStompConnection } from '@/lib/stomp';
import { useLiveRun } from '@/stores/liveRun';
import { formatTime } from '@/utils/format';
import { IntegrityBanner, SosBanner } from '../components/Banners';
import { FinishSheet } from '../components/FinishSheet';
import { HoldButton } from '../components/HoldButton';
import { HrAlertOverlay } from '../components/HrAlertOverlay';
import { LiveHeader } from '../components/LiveHeader';
import { LiveMap } from '../components/LiveMap';
import { HeartRateHero, LiveStatsGrid, RunProgressBar } from '../components/LiveStats';
import { SosSheet } from '../components/SosSheet';
import { syncLiveRun, useRunAction, useRunSocket, useSendSos } from '../hooks';
import { RunError, type RunEvent } from '../types';

/**
 * E5 Đang chạy (Main.dc.html).
 * - Mỗi lần màn được focus / app quay lại foreground: GET /runs/current → hydrate (tuyến, vệt, số liệu); 7002 → buổi đã
 *   kết thúc khi app ở nền → E6 (nếu biết runId) hoặc Trang chủ.
 * - Sau khi hydrate: STOMP /ws/running (run-live, run-events) chỉ khi màn đang hiển thị và app ở foreground; rời màn /
 *   app vào nền → ngắt, buổi chạy vẫn tiếp tục ở server. Kết nối lại → GET /runs/current để lấp vệt.
 * - Màn hình luôn sáng (expo-keep-awake). Back hệ thống → hỏi "Thoát màn này?", thoát về (tabs), KHÔNG dừng buổi chạy.
 * - Nút: SOS (giữ 2 giây), Tạm dừng / Tiếp tục (PATCH PAUSE / RESUME, 7004 → đồng bộ lại im lặng), Kết thúc (giữ 1 giây
 *   → FinishSheet: Lưu = FINISH → E6; Hủy = xác nhận thêm → DISCARD → Trang chủ).
 */
export type LiveRunScreenProps = { socketFactory?: typeof createStompConnection };

const HOME = '/(tabs)';
const summaryPath = (runId: string) => ({ pathname: '/run/summary/[runId]' as const, params: { runId } });

export function LiveRunScreen({ socketFactory = createStompConnection }: LiveRunScreenProps = {}) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const insets = useSafeAreaInsets();
  useKeepAwake();
  const active = useScreenPolling();
  const status = useLiveRun((s) => s.status);
  const sosId = useLiveRun((s) => s.sos?.sosId ?? null);
  const action = useRunAction();
  const sendSos = useSendSos();
  const [synced, setSynced] = useState(false);
  const [exitDialog, setExitDialog] = useState(false);
  const [finishOpen, setFinishOpen] = useState(false);
  const [sosOpen, setSosOpen] = useState(false);

  const leaveToSummaryOrHome = useCallback(() => {
    const runId = useLiveRun.getState().runId;
    if (runId) {
      router.replace(summaryPath(runId));
    } else {
      router.replace(HOME);
    }
  }, []);

  // Đồng bộ REST mỗi lần màn hiện lại (focus / foreground)
  useEffect(() => {
    if (!active) {
      return;
    }
    let cancelled = false;
    syncLiveRun().then(
      (result) => {
        if (cancelled) {
          return;
        }
        if (result === 'ended') {
          leaveToSummaryOrHome();
        } else {
          setSynced(true);
        }
      },
      () => {
        if (!cancelled) {
          setSynced(true); // mất mạng: vẫn mở socket, socket tự kết nối lại
        }
      },
    );
    return () => {
      cancelled = true;
    };
  }, [active, leaveToSummaryOrHome]);

  const onEvent = useCallback(
    (event: RunEvent) => {
      const data = (event.data ?? {}) as Record<string, unknown>;
      switch (event.type) {
        case 'RUN_FINISHED':
          if (event.runId) {
            router.replace(summaryPath(event.runId));
          }
          break;
        case 'HEART_RATE_ALERT_ENDED':
          if (data.outcome === 'ACKNOWLEDGED' && typeof data.mutedUntil === 'string') {
            toast.show(t('run.alert.muted', { time: formatTime(data.mutedUntil) }));
          } else if (data.outcome === 'MISSED') {
            toast.error(t('run.alert.missed'));
          }
          break;
        case 'DEVICE_DISCONNECTED':
        case 'DEVICE_RECONNECTED':
          void impactAsync(ImpactFeedbackStyle.Medium).catch(() => undefined);
          break;
        case 'STATUS_CHANGED':
          if (event.status === 'DISCARDED') {
            useLiveRun.getState().reset();
            router.replace(HOME);
          }
          break;
        default:
          break;
      }
    },
    [t],
  );

  useRunSocket(active && synced, { onEvent, onReconnected: () => void syncLiveRun() }, socketFactory);

  // Back hệ thống: hỏi trước khi thoát màn (buổi chạy vẫn tiếp tục)
  useFocusEffect(
    useCallback(() => {
      const sub = BackHandler.addEventListener('hardwareBackPress', () => {
        setExitDialog(true);
        return true;
      });
      return () => sub.remove();
    }, []),
  );

  const togglePause = async () => {
    try {
      await action.mutateAsync(status === 'PAUSED' ? 'RESUME' : 'PAUSE');
    } catch (e) {
      if (isApiError(e) && e.code === RunError.INVALID_RUN_TRANSITION) {
        await syncLiveRun().catch(() => undefined);
        return;
      }
      toast.error(getErrorMessage(e));
    }
  };

  const finish = async (kind: 'FINISH' | 'DISCARD') => {
    try {
      const result = await action.mutateAsync(kind);
      setFinishOpen(false);
      if (kind === 'DISCARD') {
        useLiveRun.getState().reset();
        toast.show(t('run.finish.discarded'));
        router.replace(HOME);
      } else if (result.summary?.id) {
        router.replace(summaryPath(result.summary.id));
      }
    } catch (e) {
      if (isApiError(e) && e.code === RunError.NO_ACTIVE_RUN) {
        setFinishOpen(false);
        leaveToSummaryOrHome();
        return;
      }
      toast.error(getErrorMessage(e));
    }
  };

  const triggerSos = async () => {
    try {
      await sendSos.mutateAsync(undefined);
    } catch (e) {
      toast.error(getErrorMessage(e));
    }
  };

  const paused = status === 'PAUSED';
  return (
    <View style={[styles.root, { paddingTop: insets.top }]} testID="live-run">
      <LiveHeader />
      <SosBanner onSafe={() => setSosOpen(true)} />
      <IntegrityBanner />
      {/* Màn thấp hoặc có băng cảnh báo: phần số liệu cuộn được, hàng nút SOS / Kết thúc luôn nằm trong màn */}
      <ScrollView style={styles.flex} contentContainerStyle={styles.stats} showsVerticalScrollIndicator={false}>
        <HeartRateHero />
        <LiveStatsGrid />
        <RunProgressBar />
        <LiveMap />
      </ScrollView>

      <View style={[styles.controls, { paddingBottom: Math.max(spacing.xxl, insets.bottom + spacing.sm) }]}>
        <HoldButton
          holdMs={2000}
          strong
          ringColor={colors.danger}
          onComplete={() => void triggerSos()}
          accessibilityLabel={t('run.live.sosLabel')}
          style={[styles.control, styles.sos]}
          testID="live-sos"
        >
          <Text style={styles.sosText}>{t('run.live.sos')}</Text>
          <Text style={styles.holdHint} color={colors.danger}>
            {t('run.live.hold2')}
          </Text>
        </HoldButton>
        <Pressable
          accessibilityRole="button"
          accessibilityState={{ busy: action.isPending }}
          disabled={action.isPending}
          onPress={() => void togglePause()}
          style={({ pressed }) => [
            styles.control,
            styles.pause,
            paused ? styles.resume : null,
            pressed && styles.pressed,
          ]}
          testID={paused ? 'live-resume' : 'live-pause'}
        >
          <Text style={[styles.pauseText, paused ? styles.resumeText : null]}>
            {paused ? `▶ ${t('run.live.resume')}` : `❚❚ ${t('run.live.pause')}`}
          </Text>
        </Pressable>
        <HoldButton
          holdMs={1000}
          ringColor={colors.ink}
          onComplete={() => setFinishOpen(true)}
          accessibilityLabel={t('run.live.finishLabel')}
          style={[styles.control, styles.finish]}
          testID="live-finish"
        >
          <Text style={styles.finishText}>{t('run.live.finish')}</Text>
          <Text style={styles.holdHint} color={colors.muted}>
            {t('run.live.hold1')}
          </Text>
        </HoldButton>
      </View>

      <HrAlertOverlay />
      <FinishSheet
        visible={finishOpen}
        busy={action.isPending}
        onClose={() => setFinishOpen(false)}
        onSave={() => void finish('FINISH')}
        onDiscard={() => void finish('DISCARD')}
      />
      <SosSheet
        visible={sosOpen}
        sosId={sosId}
        onClose={() => setSosOpen(false)}
        onResolved={() => useLiveRun.getState().clearSos()}
      />
      <Dialog
        visible={exitDialog}
        title={t('run.live.exitTitle')}
        message={t('run.live.exitMessage')}
        confirmLabel={t('run.live.exitConfirm')}
        cancelLabel={t('run.live.exitCancel')}
        onConfirm={() => {
          setExitDialog(false);
          router.replace(HOME);
        }}
        onCancel={() => setExitDialog(false)}
        testID="live-exit-dialog"
      />
    </View>
  );
}

const CONTROL_HEIGHT = 64; // Main.dc.html

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    root: { flex: 1, backgroundColor: colors.paper, gap: spacing.xs },
    flex: { flex: 1 },
    stats: { flexGrow: 1, gap: spacing.xs },
    controls: {
      flexDirection: 'row',
      gap: spacing.sm + spacing.xxs,
      paddingHorizontal: spacing.screen,
      paddingTop: spacing.md + spacing.xxs,
    },
    control: { height: CONTROL_HEIGHT, borderRadius: radius.card },
    sos: { flex: 1, borderWidth: sizes.borderDanger, borderColor: colors.danger, backgroundColor: colors.surface },
    sosText: { fontFamily: fonts.bold, fontSize: fontSizes.lg + 1, color: colors.danger },
    holdHint: { fontSize: fontSizes.xs - 1 },
    pause: { flex: 1.4, backgroundColor: colors.gold, alignItems: 'center', justifyContent: 'center' },
    pauseText: { fontFamily: fonts.bold, fontSize: fontSizes.lg + 1, color: colors.goldText },
    resume: { backgroundColor: colors.success },
    resumeText: { color: colors.white },
    pressed: { opacity: 0.85 },
    finish: { flex: 1, borderWidth: sizes.borderStrong, borderColor: colors.ink },
    finishText: { fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.ink },
  });
