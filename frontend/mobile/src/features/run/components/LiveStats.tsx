import { useEffect, useState } from 'react';
import { StyleSheet, View, useWindowDimensions } from 'react-native';
import { useTranslation } from 'react-i18next';
import { NumberText, Text } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { useLiveRun } from '@/stores/liveRun';
import { formatDistanceValue, formatDuration, formatNumber, formatPace } from '@/utils/format';
import { displayedDuration, finishHint, heartRateView, type HeartRateTone } from '../logic';

/**
 * Số liệu E5, mỗi phần tự đọc store bằng selector (bản tin 5 giây / đồng hồ 1 giây chỉ vẽ lại phần của nó).
 * Chữ đủ to khi đang chạy: nhịp tim ≥ 96 (Barlow), số khác ≥ 32.
 */
const HR_SIZE = 112; // Main.dc.html 128, giữ ≥ 96
const STAT_SIZE = 40;
/** Màn thấp (máy 360 × 640): thu gọn số và khoảng cách để bản đồ và hàng nút vẫn vừa màn. */
const COMPACT_HEIGHT = 700;
const HR_SIZE_COMPACT = 96;
const STAT_SIZE_COMPACT = 34;
const useCompact = () => useWindowDimensions().height < COMPACT_HEIGHT;

/** Nhịp tim lớn nhất màn; màu theo % ngưỡng; null → "--". */
export function HeartRateHero() {
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const compact = useCompact();
  const toneColor: Record<HeartRateTone, string> = {
    success: colors.success,
    orange: colors.orange,
    danger: colors.danger,
    ink: colors.ink,
  };

  const { t } = useTranslation();
  const heartRate = useLiveRun((s) => s.live?.heartRate);
  const threshold = useLiveRun((s) => s.live?.heartRateThreshold);
  const view = heartRateView(heartRate, threshold);
  return (
    <View
      style={[styles.hero, compact && styles.heroCompact]}
      accessibilityLabel={t('run.live.hrLabel', { value: view.text })}
    >
      <View style={styles.heroRow}>
        <NumberText
          value={view.text}
          size={compact ? HR_SIZE_COMPACT : HR_SIZE}
          weight="semi"
          color={toneColor[view.tone]}
          testID="live-hr"
        />
        <Text variant="title" style={styles.bpm}>
          {t('run.live.bpm')}
        </Text>
      </View>
      <View style={styles.heroFoot}>
        <Text variant="caption">{t('run.live.hrSource')}</Text>
        {typeof threshold === 'number' ? (
          <Text variant="caption" testID="live-threshold">
            {t('run.live.threshold', { value: threshold })}
          </Text>
        ) : null}
      </View>
    </View>
  );
}

/** Thời gian tự tăng mỗi giây khi RUNNING, khớp lại theo serverTime khi có bản tin mới; PAUSED đứng yên. */
function DurationCard() {
  const { t } = useTranslation();
  const live = useLiveRun((s) => s.live);
  const offset = useLiveRun((s) => s.clockOffsetMs);
  const [now, setNow] = useState(() => Date.now());
  const running = live?.status === 'RUNNING';
  useEffect(() => {
    if (!running) {
      return;
    }
    const timer = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(timer);
  }, [running]);
  return (
    <LiveCell
      value={formatDuration(displayedDuration(live, now, offset))}
      label={t('run.live.duration')}
      testID="live-duration"
    />
  );
}

/** Một ô số liệu: số to (Barlow, đọc được khi đang chạy) + đơn vị nhỏ, nhãn xám bên dưới; không khung hộp. */
function LiveCell({ value, unit, label, testID }: { value: string; unit?: string; label: string; testID?: string }) {
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const compact = useCompact();
  return (
    <View style={styles.cell} testID={testID}>
      <NumberText
        value={value}
        unit={unit}
        size={compact ? STAT_SIZE_COMPACT : STAT_SIZE}
        weight="semi"
        numberOfLines={1}
        adjustsFontSizeToFit
      />
      <Text style={styles.cellLabel}>{label}</Text>
    </View>
  );
}

/** Lưới 2 cột "số trên, nhãn dưới" giống E6 Tổng kết: quãng đường, thời gian, nhịp độ hiện tại, calo. */
export function LiveStatsGrid() {
  const { colors } = useTheme();
  const styles = createStyles(colors);

  const compact = useCompact();
  const { t } = useTranslation();
  const distance = useLiveRun((s) => s.live?.distanceMeters);
  const pace = useLiveRun((s) => s.live?.currentPaceSecondsPerKm);
  const calories = useLiveRun((s) => s.live?.calories);
  return (
    <View style={[styles.grid, compact && styles.gridCompact]}>
      <LiveCell
        value={formatDistanceValue(distance ?? 0)}
        unit="km"
        label={t('run.live.distance')}
        testID="live-distance"
      />
      <DurationCard />
      <LiveCell value={formatPace(pace)} unit={t('common.paceUnit')} label={t('run.live.pace')} testID="live-pace" />
      <LiveCell
        value={formatNumber(Math.round(calories ?? 0))}
        unit="kcal"
        label={t('run.live.calories')}
        testID="live-calories"
      />
    </View>
  );
}

/** Thanh tiến độ tuyến + "Còn x km" / "Sắp tới đích" / "Còn cách đích x km" (finishHint). */
export function RunProgressBar() {
  const { colors } = useTheme();
  const styles = createStyles(colors);

  const compact = useCompact();
  const { t } = useTranslation();
  const progress = useLiveRun((s) => s.live?.progress ?? 0);
  const remaining = useLiveRun((s) => s.live?.remainingMeters);
  const toFinish = useLiveRun((s) => s.live?.distanceToFinishMeters);
  const pct = Math.round(Math.min(1, Math.max(0, progress)) * 100);
  const hint = finishHint({ progress, remainingMeters: remaining, distanceToFinishMeters: toFinish });
  const near = hint.kind === 'near';
  const label =
    hint.kind === 'near'
      ? t('run.live.nearFinish')
      : t(hint.kind === 'toFinish' ? 'run.live.toFinish' : 'run.live.remaining', {
          km: formatDistanceValue(hint.meters),
        });
  return (
    <View style={[styles.progress, compact && styles.progressCompact]} testID="live-progress">
      <View style={styles.progressText}>
        <Text variant="label" weight="semibold" color={near ? colors.success : colors.ink}>
          {label}
        </Text>
        <Text variant="label" weight="regular" color={colors.muted}>
          {`${pct}%`}
        </Text>
      </View>
      <View style={styles.track} accessibilityRole="progressbar" accessibilityValue={{ min: 0, max: 100, now: pct }}>
        <View style={[styles.fill, { width: `${pct}%` }]} />
      </View>
    </View>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    hero: { paddingHorizontal: spacing.screen, paddingBottom: spacing.md, gap: spacing.xs },
    heroCompact: { paddingBottom: spacing.xs, gap: 0 },
    heroRow: { flexDirection: 'row', alignItems: 'flex-end', gap: spacing.sm },
    bpm: { paddingBottom: spacing.md },
    heroFoot: { flexDirection: 'row', justifyContent: 'space-between' },
    grid: {
      marginHorizontal: spacing.screen,
      flexDirection: 'row',
      flexWrap: 'wrap',
      rowGap: spacing.lg,
      paddingVertical: spacing.md,
      borderTopWidth: sizes.border,
      borderBottomWidth: sizes.border,
      borderColor: colors.line,
    },
    gridCompact: { rowGap: spacing.sm, paddingVertical: spacing.sm },
    cell: { width: '50%', gap: spacing.xxs, paddingRight: spacing.md },
    cellLabel: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    progress: { paddingHorizontal: spacing.screen, paddingVertical: spacing.md, gap: spacing.xs + spacing.xxs },
    progressCompact: { paddingVertical: spacing.sm },
    progressText: { flexDirection: 'row', justifyContent: 'space-between' },
    track: { height: 6, borderRadius: radius.pill, backgroundColor: colors.disabledBg },
    fill: { height: '100%', borderRadius: radius.pill, backgroundColor: colors.ink },
  });

export const LIVE_STAT_FONT = fontSizes.numMd;
