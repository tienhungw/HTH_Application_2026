import { useMemo, useState } from 'react';
import { ActivityIndicator, Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { ErrorState, Icon, Sheet, Text } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage } from '@/lib/errors';
import { StatsList, hoursMinutes, useRecentRuns, useRunStatistics } from '@/features/run';
import { formatDistanceValue } from '@/utils/format';
import { addDays, addMonths, mondayOf, vnDateString } from '@/utils/vnTime';
import { ActivityCard } from './ActivityCard';
import { ProgressChart } from './ProfileStats';

/**
 * Thống kê / Tiến trình (lọc Nguồn + Tuần/Tháng) và Danh sách hoạt động của một vận động viên.
 * owner = undefined: của tôi (GET /runs/...); có id: của bạn bè (GET /runs/users/{id}/..., chỉ bạn bè).
 */
type Tab = 'stats' | 'progress';
type Period = 'WEEK' | 'MONTH';
const RECENT_RUNS = 5;
const PERIOD_CHOICES = 8;

const dmy = (d: string) => `${d.slice(8, 10)}/${d.slice(5, 7)}/${d.slice(0, 4)}`;
const dm = (d: string) => `${d.slice(8, 10)}/${d.slice(5, 7)}`;

export function RunnerOverview({
  owner,
  ownerName,
  ownerAvatar,
  onOpenRun,
  onSeeAll,
}: {
  owner?: string;
  ownerName: string;
  ownerAvatar?: string | null;
  onOpenRun: (runId: string) => void;
  onSeeAll?: () => void;
}) {
  const { t } = useTranslation();
  const styles = useStyles();
  const { colors } = useTheme();
  const [today] = useState(() => vnDateString(Date.now()));
  const [tab, setTab] = useState<Tab>('stats');
  const [period, setPeriod] = useState<Period>('WEEK');
  const [start, setStart] = useState(() => mondayOf(vnDateString(Date.now())));
  const [sheet, setSheet] = useState<'period' | 'source' | null>(null);
  const [sheetPeriod, setSheetPeriod] = useState<Period>('WEEK');
  const stats = useRunStatistics(period, start, owner);
  const history = useRecentRuns(RECENT_RUNS, owner);

  const label = (p: Period, s: string) =>
    p === 'WEEK'
      ? `${t('profile.home.week')} - ${dm(s)} - ${dmy(addDays(s, 6))}`
      : `${t('profile.home.month')} - ${s.slice(5, 7)}/${s.slice(0, 4)}`;
  const choices = useMemo(() => {
    const first = sheetPeriod === 'WEEK' ? mondayOf(today) : `${today.slice(0, 7)}-01`;
    return Array.from({ length: PERIOD_CHOICES }, (_, i) =>
      sheetPeriod === 'WEEK' ? addDays(first, -7 * i) : addMonths(first, -i),
    );
  }, [sheetPeriod, today]);
  const buckets = stats.data?.buckets ?? [];
  const chartValues = buckets.map((b) => (b.distanceMeters ?? 0) / 1000);
  const chartLabels = buckets.map((b, i) => {
    if (period === 'WEEK') return t(`run.weekdayShort.${(i + 1) % 7}`);
    const day = Number((b.label ?? '').slice(8, 10));
    return day === 1 || day % 5 === 0 || i === buckets.length - 1 ? String(day) : null;
  });
  const recent = (history.data?.items ?? []).filter((run) => run.status !== 'DISCARDED').slice(0, RECENT_RUNS);

  return (
    <View>
      <View style={styles.section}>
        <View style={styles.segment}>
          {(['stats', 'progress'] as const).map((key) => {
            const active = tab === key;
            return (
              <Pressable
                key={key}
                accessibilityRole="tab"
                accessibilityState={{ selected: active }}
                onPress={() => setTab(key)}
                style={[styles.segmentItem, active && styles.segmentActive]}
                testID={`profile-tab-${key}`}
              >
                <Text style={[styles.segmentText, active && styles.segmentTextActive]}>{t(`profile.home.${key}`)}</Text>
              </Pressable>
            );
          })}
        </View>
        <View style={styles.filterRow}>
          <Pressable
            accessibilityRole="button"
            onPress={() => setSheet('source')}
            style={styles.pill}
            testID="profile-source"
          >
            <Text style={styles.pillText} numberOfLines={1}>
              {t('profile.home.sourceAll')}
            </Text>
            <Icon name="chevronDown" size={sizes.iconSm} color={colors.muted} />
          </Pressable>
          <Pressable
            accessibilityRole="button"
            onPress={() => {
              setSheetPeriod(period);
              setSheet('period');
            }}
            style={[styles.pill, styles.pillWide]}
            testID="profile-period"
          >
            <Text style={styles.pillText} numberOfLines={1} adjustsFontSizeToFit minimumFontScale={0.85}>
              {label(period, start)}
            </Text>
            <Icon name="chevronDown" size={sizes.iconSm} color={colors.muted} />
          </Pressable>
        </View>
      </View>

      {stats.isPending ? (
        <ActivityIndicator color={colors.primary} style={styles.loading} />
      ) : stats.isError || !stats.data ? (
        <ErrorState
          title={t('run.stats.loadError')}
          message={getErrorMessage(stats.error)}
          actionLabel={t('common.retry')}
          onAction={() => void stats.refetch()}
        />
      ) : tab === 'stats' ? (
        (stats.data.runCount ?? 0) === 0 ? (
          <EmptyState text={t('profile.home.noData')} testID="profile-stats-empty" />
        ) : (
          <StatsList stats={stats.data} testID="profile-stats" />
        )
      ) : (
        <View style={styles.progress} testID="profile-progress">
          <View style={styles.totals}>
            <View style={styles.total}>
              <Text style={styles.totalLabel}>{t('profile.home.totalDistance')}</Text>
              <Text style={styles.totalValue} testID="profile-progress-km">
                {`${formatDistanceValue(stats.data.distanceMeters ?? 0, 1)} km`}
              </Text>
            </View>
            <View style={styles.total}>
              <Text style={styles.totalLabel}>{t('profile.home.totalTime')}</Text>
              <Text style={styles.totalValue} testID="profile-progress-time">
                {hoursMinutes(stats.data.activeDurationSeconds ?? 0)}
              </Text>
            </View>
          </View>
          <ProgressChart values={chartValues} labels={chartLabels} testID="profile-progress-chart" />
        </View>
      )}

      <View style={styles.band} />
      <View style={styles.activityHeader}>
        <Text style={styles.activityTitle}>{t('profile.home.activities')}</Text>
        {onSeeAll ? (
          <Pressable
            accessibilityRole="link"
            onPress={onSeeAll}
            hitSlop={spacing.sm}
            style={styles.activityLink}
            testID="profile-activities-all"
          >
            <Icon name="search" size={sizes.iconSm} color={colors.primary} />
            <Text style={styles.activityLinkText}>{t('profile.home.searchActivities')}</Text>
          </Pressable>
        ) : null}
      </View>
      {history.isPending ? (
        <ActivityIndicator color={colors.primary} />
      ) : recent.length === 0 ? (
        <EmptyState text={t('profile.home.noActivities')} testID="profile-activities-empty" />
      ) : (
        <View style={styles.activities} testID="profile-activities">
          {recent.map((run) => (
            <ActivityCard
              key={run.id}
              run={run}
              ownerName={ownerName}
              ownerAvatar={ownerAvatar}
              mine={!owner}
              onPress={onOpenRun}
            />
          ))}
        </View>
      )}

      <Sheet visible={sheet === 'period'} onClose={() => setSheet(null)} title={t('profile.home.choosePeriod')}>
        <View style={styles.sheetSegment}>
          {(['WEEK', 'MONTH'] as const).map((p) => (
            <Pressable
              key={p}
              accessibilityRole="tab"
              accessibilityState={{ selected: sheetPeriod === p }}
              onPress={() => setSheetPeriod(p)}
              style={[styles.sheetSegmentItem, sheetPeriod === p && styles.sheetSegmentActive]}
              testID={`profile-period-${p}`}
            >
              <Text style={[styles.sheetSegmentText, sheetPeriod === p && styles.sheetSegmentTextActive]}>
                {p === 'WEEK' ? t('profile.home.byWeek') : t('profile.home.byMonth')}
              </Text>
            </Pressable>
          ))}
        </View>
        {choices.map((s, i) => {
          const selected = sheetPeriod === period && s === start;
          return (
            <Pressable
              key={s}
              accessibilityRole="button"
              onPress={() => {
                setPeriod(sheetPeriod);
                setStart(s);
                setSheet(null);
              }}
              style={[styles.option, selected && styles.optionActive]}
              testID={`profile-period-choice-${i}`}
            >
              <Text style={[styles.optionText, selected && styles.optionTextActive]}>{label(sheetPeriod, s)}</Text>
              {i === 0 ? (
                <Text style={styles.optionHint}>
                  {sheetPeriod === 'WEEK' ? t('profile.home.thisWeek') : t('profile.home.thisMonth')}
                </Text>
              ) : null}
              {selected ? <Icon name="check" size={sizes.iconSm} color={colors.primary} /> : null}
            </Pressable>
          );
        })}
      </Sheet>
      <Sheet visible={sheet === 'source'} onClose={() => setSheet(null)} title={t('profile.home.source')}>
        <Pressable
          accessibilityRole="button"
          onPress={() => setSheet(null)}
          style={[styles.option, styles.optionActive]}
        >
          <Text style={[styles.optionText, styles.optionTextActive]}>{t('profile.home.sourceAllShort')}</Text>
          <Icon name="check" size={sizes.iconSm} color={colors.primary} />
        </Pressable>
      </Sheet>
    </View>
  );
}

export function EmptyState({ text, testID }: { text: string; testID: string }) {
  const styles = useStyles();
  const { colors } = useTheme();
  return (
    <View style={styles.empty} testID={testID}>
      <View style={styles.emptyCircle}>
        <Icon name="clipboard" size={44} color={colors.primary} />
      </View>
      <Text style={styles.emptyText}>{text}</Text>
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    loading: { marginVertical: spacing.xxl },
    band: { height: spacing.sm, backgroundColor: colors.chip },
    section: { paddingHorizontal: spacing.screen, paddingTop: spacing.lg, paddingBottom: spacing.md, gap: spacing.md },
    segment: { flexDirection: 'row', gap: spacing.md },
    segmentItem: {
      flex: 1,
      height: 40,
      alignItems: 'center',
      justifyContent: 'center',
      borderRadius: radius.pill,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
    },
    segmentActive: { borderColor: colors.primary },
    segmentText: { fontFamily: fonts.medium, fontSize: fontSizes.base, color: colors.muted },
    segmentTextActive: { fontFamily: fonts.semibold, color: colors.primary },
    filterRow: { flexDirection: 'row', gap: spacing.sm },
    pill: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.xs,
      height: 40,
      paddingHorizontal: spacing.md - spacing.xxs,
      borderRadius: radius.pill,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
    },
    pillWide: { flex: 1, justifyContent: 'space-between' },
    pillText: { flexShrink: 1, fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.ink },
    progress: { gap: spacing.md, paddingHorizontal: spacing.screen, paddingBottom: spacing.md },
    totals: { flexDirection: 'row', gap: spacing.xxl },
    total: { gap: spacing.xxs },
    totalLabel: { fontFamily: fonts.regular, fontSize: fontSizes.base, color: colors.muted },
    totalValue: { fontFamily: fonts.bold, fontSize: fontSizes.xxl, color: colors.ink },
    activityHeader: {
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'space-between',
      paddingHorizontal: spacing.screen,
      paddingVertical: spacing.lg,
    },
    activityTitle: { fontFamily: fonts.bold, fontSize: fontSizes.xxl, color: colors.ink },
    activityLink: { flexDirection: 'row', alignItems: 'center', gap: spacing.xs },
    activityLinkText: { fontFamily: fonts.semibold, fontSize: fontSizes.lg, color: colors.primary },
    activities: { backgroundColor: colors.chip },
    empty: { alignItems: 'center', gap: spacing.md, paddingVertical: spacing.xxl },
    emptyCircle: {
      width: 120,
      height: 120,
      borderRadius: radius.pill,
      backgroundColor: colors.primarySoft,
      alignItems: 'center',
      justifyContent: 'center',
    },
    emptyText: { fontFamily: fonts.semibold, fontSize: fontSizes.lg, color: colors.ink, textAlign: 'center' },
    sheetSegment: {
      flexDirection: 'row',
      padding: spacing.xxs,
      borderRadius: radius.pill,
      backgroundColor: colors.chip,
      marginBottom: spacing.sm,
    },
    sheetSegmentItem: {
      flex: 1,
      height: 36,
      alignItems: 'center',
      justifyContent: 'center',
      borderRadius: radius.pill,
    },
    sheetSegmentActive: { backgroundColor: colors.surface },
    sheetSegmentText: { fontFamily: fonts.medium, fontSize: fontSizes.base, color: colors.muted },
    sheetSegmentTextActive: { fontFamily: fonts.semibold, color: colors.primary },
    option: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      minHeight: 46,
      paddingHorizontal: spacing.lg,
      borderRadius: radius.input,
    },
    optionActive: { backgroundColor: colors.primarySoft },
    optionText: { flex: 1, fontFamily: fonts.regular, fontSize: fontSizes.md, color: colors.ink },
    optionTextActive: { fontFamily: fonts.semibold, color: colors.primary },
    optionHint: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
  });
}
