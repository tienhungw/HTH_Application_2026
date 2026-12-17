import { StyleSheet, View } from 'react-native';
import Svg, { Line, Polyline, Rect, Text as SvgText } from 'react-native-svg';
import { useTranslation } from 'react-i18next';
import { Text } from '@/components/ui';
import { fonts, fontSizes, sizes, spacing } from '@/constants/theme';
import { formatDistanceValue, formatPace } from '@/utils/format';
import { vnHourMinute } from '@/utils/vnTime';
import { alertBands, downsampleSamples, splitInsights, type HrSample } from '../stats';
import type { HeartRateSeries, Split, StatusLog } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * Các khối của E8 (E8-RunDetail.dc.html): bảng từng km, biểu đồ nhịp tim, mốc trạng thái.
 */

// ---------- Từng km ----------

export function SplitsTable({ splits, totalMeters }: { splits: readonly Split[]; totalMeters: number }) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const rows = splits.map((s) => ({
    kmIndex: s.kmIndex ?? 0,
    durationSeconds: s.durationSeconds ?? 0,
    averageHeartRate: s.averageHeartRate ?? null,
  }));
  const { rows: sorted, fastest, slowest, partialIndex, partialMeters } = splitInsights(rows, totalMeters);
  if (sorted.length === 0) {
    return null;
  }
  return (
    <View style={styles.section} testID="splits">
      <Text variant="body" weight="semibold" accessibilityRole="header">
        {t('run.detail.splits')}
      </Text>
      <View style={styles.splitHead}>
        <Text variant="caption" style={styles.colKm}>
          {t('run.detail.km')}
        </Text>
        <Text variant="caption" style={styles.colTime}>
          {t('run.detail.splitTime')}
        </Text>
        <Text variant="caption" style={styles.colHr}>
          {t('run.detail.splitHr')}
        </Text>
      </View>
      {sorted.map((s) => {
        const tone = s.kmIndex === fastest ? colors.primary : s.kmIndex === slowest ? colors.orange : colors.ink;
        const partial = s.kmIndex === partialIndex;
        return (
          <View
            key={s.kmIndex}
            style={styles.splitRow}
            testID={`split-${s.kmIndex}${s.kmIndex === fastest ? '-fastest' : s.kmIndex === slowest ? '-slowest' : ''}`}
          >
            <Text style={[styles.num, styles.colKm]}>
              {partial
                ? t('run.detail.partialKm', { km: s.kmIndex, value: formatDistanceValue(partialMeters) })
                : String(s.kmIndex)}
            </Text>
            <Text style={[styles.num, styles.colTime, { color: tone }]}>
              {/* Km lẻ: quy về nhịp độ theo km để so được */}
              {formatPace(
                partial && partialMeters > 0 ? (s.durationSeconds * 1000) / partialMeters : s.durationSeconds,
              )}
            </Text>
            <Text style={[styles.num, styles.colHr]}>{s.averageHeartRate ? String(s.averageHeartRate) : '--'}</Text>
          </View>
        );
      })}
      {fastest !== null ? <Text variant="caption">{t('run.detail.splitLegend', { fastest, slowest })}</Text> : null}
    </View>
  );
}

// ---------- Nhịp tim ----------

const CHART_H = 150;
const PAD_L = 30;
const PAD_B = 18;
const PAD_T = 10;

export function HeartRateChart({
  series,
  runStartedAt,
  width,
}: {
  series: HeartRateSeries | undefined;
  runStartedAt: string | null | undefined;
  width: number;
}) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const raw: HrSample[] = (series?.samples ?? []).map((s) => ({ t: s.t ?? 0, bpm: s.bpm ?? 0 }));
  const threshold = series?.threshold ?? 0;
  const header = (
    <View style={styles.hrHead}>
      <Text variant="body" weight="semibold" accessibilityRole="header">
        {t('run.detail.heartRate')}
      </Text>
      {series?.average || series?.max ? (
        <Text variant="caption" testID="hr-legend">
          {t('run.detail.hrLegend', { avg: series?.average ?? '--', max: series?.max ?? '--' })}
        </Text>
      ) : null}
    </View>
  );
  if (raw.length === 0) {
    return (
      <View style={styles.section}>
        {header}
        <Text variant="bodySm" color={colors.muted} testID="hr-empty">
          {t('run.detail.noHeartRate')}
        </Text>
      </View>
    );
  }
  const samples = downsampleSamples(raw);
  const bands = alertBands(series?.alerts ?? [], runStartedAt, raw, threshold);
  const maxT = Math.max(1, samples[samples.length - 1]?.t ?? 1);
  const peak = Math.max(threshold, ...samples.map((s) => s.bpm));
  const floor = Math.max(0, Math.min(...samples.map((s) => s.bpm)) - 10);
  const top = peak + 10;
  const plotW = width - PAD_L;
  const plotH = CHART_H - PAD_T - PAD_B;
  const x = (sec: number) => PAD_L + (sec / maxT) * plotW;
  const y = (bpm: number) => PAD_T + plotH - ((bpm - floor) / Math.max(1, top - floor)) * plotH;
  const minutes = (sec: number) => `${Math.round(sec / 60)}'`;

  return (
    <View style={styles.section} testID="hr-chart">
      {header}
      <Svg width={width} height={CHART_H}>
        {bands.map((b, i) => (
          <Rect
            key={`band${i}`}
            x={x(b.start)}
            y={PAD_T}
            width={Math.max(2, x(b.end) - x(b.start))}
            height={plotH}
            fill={colors.dangerSoft}
            testID={`hr-band-${i}`}
          />
        ))}
        {threshold > 0 ? (
          <>
            <Line
              x1={PAD_L}
              x2={width}
              y1={y(threshold)}
              y2={y(threshold)}
              stroke={colors.danger}
              strokeWidth={1.2}
              strokeDasharray="4 4"
              testID="hr-threshold"
            />
            <SvgText
              x={width - 2}
              y={y(threshold) - 4}
              fontSize={10}
              fill={colors.dangerText}
              textAnchor="end"
              fontFamily={fonts.regular}
            >
              {t('run.detail.thresholdLabel', { value: threshold })}
            </SvgText>
          </>
        ) : null}
        <Polyline
          points={samples.map((s) => `${x(s.t).toFixed(1)},${y(s.bpm).toFixed(1)}`).join(' ')}
          fill="none"
          stroke={colors.ink}
          strokeWidth={2}
          strokeLinejoin="round"
          testID="hr-line"
        />
        {[0, maxT / 2, maxT].map((sec, i) => (
          <SvgText
            key={`x${i}`}
            x={x(sec)}
            y={CHART_H - 3}
            fontSize={10}
            fill={colors.muted}
            textAnchor={i === 0 ? 'start' : i === 2 ? 'end' : 'middle'}
            fontFamily={fonts.regular}
          >
            {minutes(sec)}
          </SvgText>
        ))}
        {[floor, top].map((v, i) => (
          <SvgText
            key={`y${i}`}
            x={PAD_L - 4}
            y={y(v) + (i === 0 ? 0 : 8)}
            fontSize={10}
            fill={colors.muted}
            textAnchor="end"
            fontFamily={fonts.regular}
          >
            {String(Math.round(v))}
          </SvgText>
        ))}
      </Svg>
      {(series?.alerts ?? []).map((a) => (
        <Text key={a.alertId} variant="caption" color={colors.dangerText}>
          {t(`run.detail.alertLine.${a.outcome ?? 'OPEN'}`, {
            time: a.startedAt ? vnHourMinute(a.startedAt) : '',
            bpm: a.heartRate,
          })}
        </Text>
      ))}
    </View>
  );
}

// ---------- Mốc trạng thái ----------

export function StatusTimeline({ items }: { items: readonly StatusLog[] }) {
  const styles = useStyles();
  const { t } = useTranslation();
  if (items.length === 0) {
    return null;
  }
  return (
    <View style={styles.section} testID="status-timeline">
      <Text variant="body" weight="semibold" accessibilityRole="header">
        {t('run.detail.timeline')}
      </Text>
      {items.map((log, i) => (
        <View key={`${log.at ?? i}-${i}`} style={styles.timelineRow}>
          <Text style={[styles.num, styles.timelineTime]}>{log.at ? vnHourMinute(log.at) : '--'}</Text>
          <View style={styles.dot} />
          <Text variant="bodySm" style={styles.flex}>
            {t(`run.detail.status.${log.fromStatus ? log.toStatus : 'START'}`, { defaultValue: log.toStatus ?? '' })}
            {log.reason ? ` · ${t(`run.detail.reason.${log.reason}`, { defaultValue: log.reason })}` : ''}
          </Text>
        </View>
      ))}
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    section: {
      paddingHorizontal: spacing.screen,
      paddingVertical: spacing.lg + spacing.xxs,
      borderBottomWidth: sizes.border,
      borderBottomColor: colors.line,
      gap: spacing.sm,
    },
    splitHead: { flexDirection: 'row', paddingVertical: spacing.xs + spacing.xxs },
    splitRow: {
      flexDirection: 'row',
      alignItems: 'center',
      paddingVertical: spacing.xs + spacing.xxs,
      borderTopWidth: sizes.border,
      borderTopColor: colors.line,
    },
    num: { fontFamily: fonts.numberSemi, fontSize: fontSizes.xxl, color: colors.ink },
    colKm: { flex: 1.2 },
    colTime: { flex: 1 },
    colHr: { flex: 1, textAlign: 'right' },
    hrHead: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'baseline' },
    timelineRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    timelineTime: { width: 52, fontSize: fontSizes.lg },
    dot: { width: 8, height: 8, borderRadius: 4, backgroundColor: colors.ink },
    flex: { flex: 1 },
  });
}
