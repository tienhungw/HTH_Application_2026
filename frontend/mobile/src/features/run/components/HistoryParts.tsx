import { Pressable, StyleSheet, View, useWindowDimensions } from 'react-native';
import { useTranslation } from 'react-i18next';
import type { TFunction } from 'i18next';
import { BarChart, Icon, Tag, Text } from '@/components/ui';
import { fonts, fontSizes, radius, shadows, sizes, spacing } from '@/constants/theme';
import { formatDistanceValue, formatDuration, formatNumber, formatPace } from '@/utils/format';
import { addDays, vnDayMonth, vnHourMinute, vnParts } from '@/utils/vnTime';
import { PERIODS, periodStart, type StatsPeriod } from '../stats';
import type { RunStatistics, RunSummary } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * Các khối của E9 Lịch sử / E10 Thống kê (E9-History.dc.html).
 */

// ---------- E9 ----------

/**
 * Một buổi chạy: biểu tượng tuyến (RunSummaryResponse chưa có hình tuyến), ngày giờ, km · thời gian · nhịp độ · kcal,
 * tag "Đang xem xét" (U15).
 * TODO(api): RunSummaryResponse chưa có trackPreview → chưa vẽ được RouteThumbnail ở dòng lịch sử (dùng icon tuyến).
 * TODO(api): chưa có tên sự kiện / CLB của buổi chạy → chưa hiện tag "<tên sự kiện> · <tên CLB>" (U15).
 */
export function HistoryRow({ run, onPress }: { run: RunSummary; onPress: (id: string) => void }) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const started = run.startedAt ?? '';
  return (
    <Pressable
      accessibilityRole="button"
      onPress={() => run.id && onPress(run.id)}
      style={({ pressed }) => [styles.row, pressed && styles.pressed]}
      testID={`history-row-${run.id}`}
    >
      <View style={styles.routeIcon}>
        <Icon name="run" color={colors.primary} />
      </View>
      <View style={styles.flex}>
        <Text variant="caption">
          {started
            ? `${t(`run.weekday.${vnParts(started).weekday}`)} ${vnDayMonth(started)} · ${vnHourMinute(started)}`
            : ''}
        </Text>
        <Text variant="bodySm" weight="bold">
          {/* Khoảng trắng không ngắt ( ) giữ số đi liền đơn vị khi dòng bị xuống hàng ("155 kcal" không tách đôi) */}
          {[
            `${formatDistanceValue(run.distanceMeters ?? 0)} km`,
            formatDuration(run.activeDurationSeconds ?? 0),
            `${formatPace(run.averagePaceSecondsPerKm)} ${t('common.paceUnit')}`,
            `${formatNumber(Math.round(run.calories ?? 0))} kcal`,
          ].join(' · ')}
        </Text>
        {run.integrityStatus === 'SUSPECTED' ? (
          <View style={styles.tags}>
            <Tag label={t('run.live.reviewing')} tone="warn" testID={`history-suspected-${run.id}`} />
          </View>
        ) : null}
      </View>
    </Pressable>
  );
}

/** Tiêu đề nhóm tháng: "Tháng 11/2026" + tổng km tháng (từ các dòng đã tải). */
export function MonthHeader({ month, year, totalMeters }: { month: number; year: number; totalMeters: number }) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  return (
    <View style={styles.monthHeader} testID={`month-${year}-${month}`}>
      <Text variant="overline">{t('run.history.month', { month, year })}</Text>
      <Text variant="label" weight="semibold" color={colors.muted}>
        {`${formatDistanceValue(totalMeters, 1)} km`}
      </Text>
    </View>
  );
}

// ---------- E10 ----------

export function periodTitle(t: TFunction, period: StatsPeriod, date: string): string {
  const start = periodStart(period, date);
  const [y, m] = start.split('-').map(Number);
  switch (period) {
    case 'WEEK': {
      const end = addDays(start, 6);
      return t('run.stats.weekRange', {
        from: `${start.slice(8, 10)}/${start.slice(5, 7)}`,
        to: `${end.slice(8, 10)}/${end.slice(5, 7)}`,
      });
    }
    case 'MONTH':
      return t('run.history.month', { month: m, year: y });
    case 'YEAR':
      return t('run.stats.year', { year: y });
    default:
      return t('run.stats.all');
  }
}

export type PeriodSwitcherProps = {
  period: StatsPeriod;
  date: string;
  canPrev: boolean;
  canNext: boolean;
  onPeriod: (p: StatsPeriod) => void;
  onPrev: () => void;
  onNext: () => void;
};

/** Tuần / Tháng / Năm / Tất cả + mũi tên đổi kỳ (ALL không có mũi tên; không sang tương lai). */
export function PeriodSwitcher({ period, date, canPrev, canNext, onPeriod, onPrev, onNext }: PeriodSwitcherProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  return (
    <View style={styles.periodWrap}>
      <View style={styles.segment} accessibilityRole="tablist">
        {PERIODS.map((p, i) => {
          const active = p === period;
          return (
            <Pressable
              key={p}
              accessibilityRole="tab"
              accessibilityState={{ selected: active }}
              onPress={() => onPeriod(p)}
              style={[styles.segmentItem, i > 0 && styles.segmentDivider, active && styles.segmentActive]}
              testID={`period-${p}`}
            >
              <Text style={[styles.segmentText, active && styles.segmentTextActive]}>{t(`run.stats.period.${p}`)}</Text>
            </Pressable>
          );
        })}
      </View>
      <View style={styles.nav}>
        {period === 'ALL' ? (
          <View style={styles.navBtn} />
        ) : (
          <Pressable
            accessibilityRole="button"
            accessibilityLabel={t('run.stats.prev')}
            disabled={!canPrev}
            onPress={onPrev}
            style={styles.navBtn}
            testID="period-prev"
          >
            <Icon name="back" color={canPrev ? colors.ink : colors.disabledBg} />
          </Pressable>
        )}
        <Text variant="body" weight="bold" testID="period-title">
          {periodTitle(t, period, date)}
        </Text>
        {period === 'ALL' ? (
          <View style={styles.navBtn} />
        ) : (
          <Pressable
            accessibilityRole="button"
            accessibilityLabel={t('run.stats.next')}
            accessibilityState={{ disabled: !canNext }}
            disabled={!canNext}
            onPress={onNext}
            style={styles.navBtn}
            testID="period-next"
          >
            <Icon name="chevronRight" color={canNext ? colors.ink : colors.disabledBg} />
          </Pressable>
        )}
      </View>
    </View>
  );
}

/** Nhãn trục x theo kỳ: tháng → 1 / 15 / ngày cuối; tuần → T2…CN; năm / tất cả → tháng. */
export function bucketLabels(period: StatsPeriod, labels: readonly string[], t: TFunction): (string | null)[] {
  const n = labels.length;
  return labels.map((label, i) => {
    if (period === 'WEEK') {
      return t(`run.weekdayShort.${(i + 1) % 7}`);
    }
    if (period === 'MONTH') {
      const day = Number(label.slice(8, 10));
      return i === 0 || day === 15 || i === n - 1 ? String(day) : null;
    }
    if (period === 'YEAR') {
      return String(Number(label.slice(5, 7)));
    }
    // ALL: ô theo tháng, ghi năm ở ô đầu và ở tháng 1 mỗi năm
    return i === 0 || label.endsWith('-01') ? label.slice(0, 4) : null;
  });
}

/** Biểu đồ cột quãng đường theo ô (ngày / tháng). MONTH: "Quãng đường mỗi ngày trong tháng (km)". */
export function DailyDistanceChart({ period, stats }: { period: StatsPeriod; stats: RunStatistics }) {
  const styles = useStyles();
  const { t } = useTranslation();
  const { width } = useWindowDimensions();
  const buckets = stats.buckets ?? [];
  const values = buckets.map((b) => (b.distanceMeters ?? 0) / 1000);
  return (
    <View style={styles.chartCard} testID="stats-chart">
      <Text variant="label" weight="bold">
        {t(`run.stats.chartTitle.${period}`)}
      </Text>
      <BarChart
        values={values}
        labels={bucketLabels(
          period,
          buckets.map((b) => b.label ?? ''),
          t,
        )}
        width={width - spacing.screen * 2 - spacing.md * 2}
        formatValue={(v) => formatNumber(v, 1)}
        testID="stats-bars"
      />
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    flex: { flex: 1 },
    row: {
      flexDirection: 'row',
      gap: spacing.md,
      alignItems: 'center',
      padding: spacing.sm + spacing.xxs,
      paddingHorizontal: spacing.md,
      borderRadius: radius.card,
      backgroundColor: colors.surface,
      marginHorizontal: spacing.lg,
      marginBottom: spacing.sm,
      ...shadows.card,
    },
    pressed: { opacity: 0.85 },
    routeIcon: {
      width: 48,
      height: 48,
      borderRadius: radius.sm,
      backgroundColor: colors.primarySoft,
      alignItems: 'center',
      justifyContent: 'center',
    },
    tags: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.xs, marginTop: spacing.xs },
    monthHeader: {
      flexDirection: 'row',
      justifyContent: 'space-between',
      alignItems: 'baseline',
      paddingHorizontal: spacing.xl,
      paddingTop: spacing.md,
      paddingBottom: spacing.sm,
      backgroundColor: colors.paper,
    },
    periodWrap: { gap: spacing.xxs },
    segment: {
      flexDirection: 'row',
      marginHorizontal: spacing.screen,
      borderWidth: sizes.border,
      borderColor: colors.inputBorder,
      borderRadius: radius.input,
      overflow: 'hidden',
      backgroundColor: colors.surface,
    },
    segmentItem: { flex: 1, height: 38, alignItems: 'center', justifyContent: 'center' },
    segmentDivider: { borderLeftWidth: sizes.border, borderLeftColor: colors.inputBorder },
    segmentActive: { backgroundColor: colors.primary },
    segmentText: { fontFamily: fonts.regular, fontSize: fontSizes.base, color: colors.ink },
    segmentTextActive: { fontFamily: fonts.semibold, color: colors.white },
    nav: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', paddingHorizontal: spacing.sm },
    navBtn: { width: sizes.touch, height: sizes.touch, alignItems: 'center', justifyContent: 'center' },
    chartCard: {
      marginHorizontal: spacing.screen,
      marginTop: spacing.md,
      padding: spacing.md,
      paddingBottom: spacing.xs + spacing.xxs,
      borderRadius: radius.card,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
      gap: spacing.sm,
    },
  });
}
