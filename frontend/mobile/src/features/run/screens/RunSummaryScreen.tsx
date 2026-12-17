import { useCallback, useEffect, useState } from 'react';
import { ActivityIndicator, BackHandler, ScrollView, StyleSheet, View } from 'react-native';
import { router, useFocusEffect, useLocalSearchParams } from 'expo-router';
import { useQueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { SafeAreaView } from 'react-native-safe-area-context';
import { Button, ErrorState, NumberText, StatusPill, Text } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import dayjs from '@/lib/dayjs';
import { getErrorMessage } from '@/lib/errors';
import { useLiveRun } from '@/stores/liveRun';
import { formatDistanceValue, formatDuration, formatNumber, formatPace } from '@/utils/format';
import { ShareToClubButton } from '../components/ShareToClubButton';
import { runKeys, useRunDetail } from '../hooks';
import { completionPercent } from '../logic';
import type { RunSummary } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * E6 Hoàn thành (E6-Finished.dc.html). Dữ liệu: RunSummaryResponse từ FINISH hoặc data của RUN_FINISHED (store); mở
 * thẳng bằng runId mà store trống → GET /runs/{runId}.
 * Vào màn: liveRun.reset() (socket running đã ngắt khi rời E5, keep-awake tắt theo E5), làm mới các query buổi chạy /
 * trang chủ / lịch sử. Back hệ thống → Trang chủ.
 */
const HOME = '/(tabs)';
const HERO_SIZE = 112; // E6 120

export function RunSummaryScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const { runId } = useLocalSearchParams<{ runId: string }>();
  const client = useQueryClient();
  // Giữ tóm tắt trong state của màn trước khi reset store
  const [fromStore] = useState<RunSummary | null>(() => {
    const s = useLiveRun.getState().summary;
    return s && (!runId || s.id === runId) ? s : null;
  });
  const detail = useRunDetail(runId, fromStore === null);
  const summary: RunSummary | null = fromStore ?? detail.data ?? null;

  useEffect(() => {
    useLiveRun.getState().reset();
    void client.invalidateQueries({ queryKey: runKeys.all });
    void client.invalidateQueries({ queryKey: ['home'] });
    void client.invalidateQueries({ queryKey: ['history'] });
  }, [client]);

  useFocusEffect(
    useCallback(() => {
      const sub = BackHandler.addEventListener('hardwareBackPress', () => {
        router.replace(HOME);
        return true;
      });
      return () => sub.remove();
    }, []),
  );

  if (!summary) {
    return (
      <SafeAreaView style={styles.safe}>
        {detail.isError ? (
          <ErrorState
            title={t('run.summary.loadError')}
            message={getErrorMessage(detail.error)}
            actionLabel={t('common.retry')}
            onAction={() => void detail.refetch()}
            secondaryLabel={t('run.summary.home')}
            onSecondary={() => router.replace(HOME)}
          />
        ) : (
          <ActivityIndicator style={styles.loading} color={colors.primary} />
        )}
      </SafeAreaView>
    );
  }

  const counted = summary.counted === true;
  const cheat = summary.integrityStatus === 'CONFIRMED_CHEAT';
  const pct = completionPercent(summary.completionRatio);
  const start = summary.startedAt ? dayjs(summary.startedAt).tz() : null;
  const end = summary.finishedAt ? dayjs(summary.finishedAt).tz() : null;
  const hr = (v: number | null | undefined) => (typeof v === 'number' && v > 0 ? `${formatNumber(v)} bpm` : '--');
  // Lưới 2 cột "giá trị trên, nhãn dưới" giống E8 Chi tiết buổi chạy
  const stats: { id: string; value: string; label: string; testID?: string }[] = [
    { id: 'duration', value: formatDuration(summary.activeDurationSeconds ?? 0), label: t('run.summary.duration') },
    {
      id: 'pace',
      value: `${formatPace(summary.averagePaceSecondsPerKm)} ${t('common.paceUnit')}`,
      label: t('run.summary.pace'),
    },
    { id: 'avgHr', value: hr(summary.averageHeartRate), label: t('run.summary.avgHr'), testID: 'summary-avg-hr' },
    { id: 'maxHr', value: hr(summary.maxHeartRate), label: t('run.summary.maxHr'), testID: 'summary-max-hr' },
    {
      id: 'kcal',
      value: `${formatNumber(Math.round(summary.calories ?? 0))} kcal`,
      label: t('run.summary.calories'),
    },
    { id: 'completion', value: pct !== null ? `${pct}%` : '--', label: t('run.summary.completionLabel') },
  ];

  return (
    <SafeAreaView style={styles.safe} edges={['top', 'bottom']}>
      <ScrollView contentContainerStyle={styles.content}>
        {start ? (
          <Text variant="label" weight="regular" color={colors.muted}>
            {`${start.format('dddd, DD/MM · HH:mm')}${end ? ` – ${end.format('HH:mm')}` : ''}`}
          </Text>
        ) : null}
        <View style={styles.pillRow}>
          <StatusPill status="finished" label={t('run.summary.finished')} testID="summary-pill" />
        </View>
        {counted && !cheat ? (
          <View style={styles.trophy} testID="summary-trophy">
            <Text style={styles.trophyIcon}>🏆</Text>
            <Text variant="h2">{t('run.summary.congrats')}</Text>
          </View>
        ) : null}

        <View style={styles.hero}>
          <NumberText
            value={formatDistanceValue(summary.distanceMeters ?? 0)}
            unit="km"
            size={HERO_SIZE}
            weight="semi"
          />
          {pct !== null ? (
            <Text variant="bodySm" weight="semibold" color={colors.success} testID="summary-completion">
              {t('run.summary.completion', { pct })}
            </Text>
          ) : null}
          {summary.finishReason === 'AUTO_ARRIVED' ? (
            <Text variant="bodySm" color={colors.ink2} testID="summary-auto-arrived">
              {t('run.summary.autoArrived')}
            </Text>
          ) : null}
          {summary.finishReason === 'AUTO_ABANDONED' ? (
            <Text variant="bodySm" color={colors.ink2} testID="summary-auto-abandoned">
              {t('run.summary.autoAbandoned')}
            </Text>
          ) : null}
        </View>

        {summary.integrityStatus === 'SUSPECTED' ? (
          <View style={[styles.card, styles.warn]} testID="summary-suspected">
            <Text variant="bodySm" weight="semibold" color={colors.warnText}>
              {t('run.summary.suspected')}
            </Text>
          </View>
        ) : null}
        {cheat ? (
          <View style={[styles.card, styles.danger]} testID="summary-cheat">
            <Text variant="bodySm" weight="semibold" color={colors.dangerText}>
              {t('run.summary.cheat')}
            </Text>
            {(summary.integrityReasons ?? []).map((r) => (
              <Text key={r} variant="caption" color={colors.dangerText}>
                {`• ${t(`run.integrity.${r}`, { defaultValue: r })}`}
              </Text>
            ))}
          </View>
        ) : null}
        {!counted ? (
          <View style={[styles.card, styles.info]} testID="summary-not-counted">
            <Text variant="bodySm" color={colors.ink2}>
              {t('run.summary.notCounted')}
            </Text>
          </View>
        ) : null}

        <View style={styles.grid} testID="summary-stats">
          {stats.map((g) => (
            <View key={g.id} style={styles.cell} testID={g.testID}>
              <Text style={styles.cellValue} numberOfLines={1} adjustsFontSizeToFit minimumFontScale={0.8}>
                {g.value}
              </Text>
              <Text style={styles.cellLabel}>{g.label}</Text>
            </View>
          ))}
        </View>
      </ScrollView>
      <View style={styles.footer}>
        <ShareToClubButton runId={summary.id ?? runId} startedAt={summary.startedAt} />
        <Button
          title={t('run.summary.detail')}
          size="lg"
          onPress={() => router.replace({ pathname: '/run/[runId]', params: { runId: summary.id ?? runId } })}
          testID="summary-detail"
        />
        <Button
          title={t('run.summary.home')}
          variant="outline"
          onPress={() => router.replace(HOME)}
          testID="summary-home"
        />
      </View>
    </SafeAreaView>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    safe: { flex: 1, backgroundColor: colors.paper },
    loading: { flex: 1 },
    content: { paddingHorizontal: spacing.screen, paddingTop: spacing.xxl, paddingBottom: spacing.xl, gap: spacing.md },
    pillRow: { flexDirection: 'row' },
    trophy: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    trophyIcon: { fontSize: 32 },
    hero: { borderTopWidth: 2, borderTopColor: colors.ink, paddingTop: spacing.md + spacing.xxs, gap: spacing.xs },
    card: { padding: spacing.md + spacing.xxs, borderRadius: radius.card, gap: spacing.xs },
    warn: { backgroundColor: colors.warnSoft },
    danger: { backgroundColor: colors.dangerSoft },
    info: { backgroundColor: colors.chip },
    grid: {
      flexDirection: 'row',
      flexWrap: 'wrap',
      rowGap: spacing.lg,
      marginTop: spacing.sm,
      paddingTop: spacing.lg,
      borderTopWidth: sizes.border,
      borderTopColor: colors.line,
    },
    cell: { width: '50%', gap: spacing.xxs, paddingRight: spacing.md },
    cellValue: { fontFamily: fonts.semibold, fontSize: fontSizes.xxl, color: colors.ink },
    cellLabel: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    footer: { paddingHorizontal: spacing.screen, paddingBottom: spacing.lg, gap: spacing.sm + spacing.xxs },
  });
}
