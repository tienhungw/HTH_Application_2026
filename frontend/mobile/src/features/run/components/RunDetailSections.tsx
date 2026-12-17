import { StyleSheet, View } from 'react-native';
import Svg, { Defs, Line, LinearGradient, Path, Stop, Text as SvgText } from 'react-native-svg';
import { useTranslation } from 'react-i18next';
import { Text } from '@/components/ui';
import { fonts, fontSizes, radius, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { formatDistanceValue, formatDuration, formatPace } from '@/utils/format';
import { downsampleSamples, splitInsights, type HrSample } from '../stats';
import type { HeartRateSeries, Split } from '../types';

/**
 * Các khối dưới của chi tiết buổi chạy (theo mẫu): Vòng hoạt động (từng km + thanh tốc độ), Tốc độ (biểu đồ nhịp độ
 * theo km, dựng từ splits vì điểm GPS bị dọn sau 30 ngày) và Nhịp tim (biểu đồ vùng + TB / tối đa).
 * Nhịp bước và độ cao không có dữ liệu → không hiển thị.
 */

type Lap = { km: number; label: string; pace: number; hr: number | null };

export function lapsOf(splits: readonly Split[], totalMeters: number): Lap[] {
  const rows = splits.map((s) => ({
    kmIndex: s.kmIndex ?? 0,
    durationSeconds: s.durationSeconds ?? 0,
    averageHeartRate: s.averageHeartRate ?? null,
  }));
  const { rows: sorted, partialIndex, partialMeters } = splitInsights(rows, totalMeters);
  return sorted
    .filter((s) => s.durationSeconds > 0)
    .map((s) => {
      const partial = s.kmIndex === partialIndex && partialMeters > 0;
      return {
        km: s.kmIndex,
        label: partial ? formatDistanceValue(partialMeters) : String(s.kmIndex),
        // Km lẻ: quy về nhịp độ theo km để so được
        pace: partial ? (s.durationSeconds * 1000) / partialMeters : s.durationSeconds,
        hr: s.averageHeartRate ?? null,
      };
    });
}

function SectionTitle({ title, testID }: { title: string; testID?: string }) {
  const styles = useStyles();
  return (
    <Text style={styles.title} accessibilityRole="header" testID={testID}>
      {title}
    </Text>
  );
}

function Summary({ items }: { items: { value: string; label: string }[] }) {
  const styles = useStyles();
  return (
    <View style={styles.summary}>
      {items.map((i) => (
        <View key={i.label} style={styles.summaryItem}>
          <Text style={styles.summaryValue}>{i.value}</Text>
          <Text style={styles.summaryLabel}>{i.label}</Text>
        </View>
      ))}
    </View>
  );
}

// ---------- Vòng hoạt động ----------

export function LapsSection({ splits, totalMeters }: { splits: readonly Split[]; totalMeters: number }) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const laps = lapsOf(splits, totalMeters);
  if (laps.length === 0) return null;
  const fastest = Math.min(...laps.map((l) => l.pace));
  const slowest = Math.max(...laps.map((l) => l.pace));
  return (
    <View style={styles.section} testID="laps">
      <SectionTitle title={t('run.view.laps')} />
      <View style={styles.lapHead}>
        <Text style={[styles.lapHeadText, styles.colKm]}>{t('run.view.lapKm')}</Text>
        <Text style={[styles.lapHeadText, styles.colPace]}>{t('run.view.lapPace')}</Text>
        <View style={styles.colBar} />
        <Text style={[styles.lapHeadText, styles.colHr]}>{t('run.view.lapHr')}</Text>
      </View>
      {laps.map((l) => {
        // Thanh dài theo tốc độ: nhanh nhất = đầy, chậm nhất ≈ 35%
        const ratio = slowest === fastest ? 1 : 0.35 + (0.65 * (slowest - l.pace)) / (slowest - fastest);
        const best = laps.length > 1 && l.pace === fastest;
        return (
          <View key={l.km} style={styles.lapRow} testID={`lap-${l.km}`}>
            <Text style={[styles.lapText, styles.colKm]}>{l.label}</Text>
            <Text style={[styles.lapText, styles.colPace, best && { color: colors.primary }]}>
              {formatPace(l.pace)}
            </Text>
            <View style={styles.colBar}>
              <View
                style={[
                  styles.bar,
                  { width: `${Math.round(ratio * 100)}%`, backgroundColor: colors.primary, opacity: best ? 1 : 0.45 },
                ]}
              />
            </View>
            <Text style={[styles.lapText, styles.colHr]}>{l.hr ? String(l.hr) : '--'}</Text>
          </View>
        );
      })}
    </View>
  );
}

// ---------- Biểu đồ vùng dùng chung ----------

const CHART_H = 170;
const PAD_L = 40;
const PAD_B = 22;
const PAD_T = 12;

function AreaChart({
  id,
  points,
  width,
  color,
  yLabel,
  xLabels,
  refLine,
  invert,
  testID,
}: {
  id: string;
  points: { x: number; y: number }[];
  width: number;
  color: string;
  yLabel: (v: number) => string;
  xLabels: { x: number; label: string }[];
  refLine?: { y: number; color: string } | null;
  /** true: giá trị nhỏ ở trên (nhịp độ: ít giây/km = nhanh) */
  invert?: boolean;
  testID?: string;
}) {
  const { colors } = useTheme();
  const xs = points.map((p) => p.x);
  const ys = points.map((p) => p.y).concat(refLine ? [refLine.y] : []);
  const minX = Math.min(...xs);
  const maxX = Math.max(...xs);
  const span = Math.max(1, Math.max(...ys) - Math.min(...ys));
  const lo = Math.min(...ys) - span * 0.15;
  const hi = Math.max(...ys) + span * 0.15;
  const plotW = width - PAD_L;
  const plotH = CHART_H - PAD_T - PAD_B;
  const X = (v: number) => PAD_L + ((v - minX) / Math.max(1e-9, maxX - minX)) * plotW;
  const Y = (v: number) => {
    const r = (v - lo) / Math.max(1e-9, hi - lo);
    return PAD_T + (invert ? r : 1 - r) * plotH;
  };
  const line = points.map((p, i) => `${i === 0 ? 'M' : 'L'}${X(p.x).toFixed(1)},${Y(p.y).toFixed(1)}`).join(' ');
  const base = PAD_T + plotH;
  const area = `${line} L${X(maxX).toFixed(1)},${base} L${X(minX).toFixed(1)},${base} Z`;
  const ticks = [lo + (hi - lo) * 0.15, (lo + hi) / 2, hi - (hi - lo) * 0.15];
  return (
    <Svg width={width} height={CHART_H} testID={testID}>
      <Defs>
        <LinearGradient id={`area-${id}`} x1="0" y1="0" x2="0" y2="1">
          <Stop offset="0" stopColor={color} stopOpacity={0.35} />
          <Stop offset="1" stopColor={color} stopOpacity={0.03} />
        </LinearGradient>
      </Defs>
      {ticks.map((v, i) => (
        <Line key={`g${i}`} x1={PAD_L} x2={width} y1={Y(v)} y2={Y(v)} stroke={colors.line} strokeWidth={1} />
      ))}
      {ticks.map((v, i) => (
        <SvgText
          key={`y${i}`}
          x={PAD_L - 6}
          y={Y(v) + 4}
          fontSize={10}
          fill={colors.muted}
          textAnchor="end"
          fontFamily={fonts.regular}
        >
          {yLabel(v)}
        </SvgText>
      ))}
      <Path d={area} fill={`url(#area-${id})`} />
      <Path d={line} fill="none" stroke={color} strokeWidth={2} strokeLinejoin="round" />
      {refLine ? (
        <Line
          x1={PAD_L}
          x2={width}
          y1={Y(refLine.y)}
          y2={Y(refLine.y)}
          stroke={refLine.color}
          strokeWidth={1.2}
          strokeDasharray="5 4"
        />
      ) : null}
      {xLabels.map((l, i) => (
        <SvgText
          key={`x${i}`}
          x={X(l.x)}
          y={CHART_H - 5}
          fontSize={10}
          fill={colors.muted}
          textAnchor={i === 0 ? 'start' : i === xLabels.length - 1 ? 'end' : 'middle'}
          fontFamily={fonts.regular}
        >
          {l.label}
        </SvgText>
      ))}
    </Svg>
  );
}

// ---------- Tốc độ ----------

export function PaceSection({
  splits,
  totalMeters,
  movingSeconds,
  averagePace,
  width,
}: {
  splits: readonly Split[];
  totalMeters: number;
  movingSeconds: number;
  averagePace: number | undefined;
  width: number;
}) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const laps = lapsOf(splits, totalMeters);
  if (laps.length === 0) return null;
  // Mỗi km một điểm ở cuối km (km lẻ: tại tổng quãng đường); thêm điểm đầu = km 1 để vùng bắt đầu từ 0
  const pts = laps.map((l, i) => ({
    x: i === laps.length - 1 && totalMeters / 1000 < l.km ? totalMeters / 1000 : l.km,
    y: l.pace,
  }));
  const first = pts[0];
  const points = first ? [{ x: 0, y: first.y }, ...pts] : pts;
  const maxKm = points[points.length - 1]?.x ?? 1;
  const step = Math.max(1, Math.ceil(maxKm / 5));
  const xLabels = [{ x: 0, label: '0' }];
  for (let k = step; k < maxKm - step / 2; k += step) xLabels.push({ x: k, label: `${k}` });
  xLabels.push({ x: maxKm, label: `${formatDistanceValue(Math.max(totalMeters, maxKm * 1000))} km` });
  return (
    <View style={styles.section} testID="pace-section">
      <SectionTitle title={t('run.view.speed')} />
      <Summary
        items={[
          { value: formatDuration(movingSeconds), label: t('run.view.movingTime') },
          { value: `${formatPace(averagePace)} ${t('common.paceUnit')}`, label: t('run.view.avgPace') },
        ]}
      />
      <AreaChart
        id="pace"
        points={points}
        width={width}
        color={colors.primary}
        yLabel={(v) => formatPace(v)}
        xLabels={xLabels}
        refLine={averagePace ? { y: averagePace, color: colors.muted } : null}
        invert
        testID="pace-chart"
      />
      <Text style={styles.caption}>{t('run.view.paceCaption')}</Text>
    </View>
  );
}

// ---------- Nhịp tim ----------

export function HeartRateSection({
  series,
  average,
  max,
  width,
}: {
  series: HeartRateSeries | undefined;
  average: number | undefined;
  max: number | undefined;
  width: number;
}) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const raw: HrSample[] = (series?.samples ?? [])
    .map((s) => ({ t: s.t ?? 0, bpm: s.bpm ?? 0 }))
    .filter((s) => s.bpm > 0);
  const avg = series?.average ?? average;
  const peak = series?.max ?? max;
  if (raw.length === 0 && !avg && !peak) return null;
  const samples = downsampleSamples(raw, 120);
  const maxT = samples[samples.length - 1]?.t ?? 0;
  const threshold = series?.threshold ?? 0;
  return (
    <View style={styles.section} testID="hr-section">
      <SectionTitle title={t('run.view.heartRate')} />
      <Summary
        items={[
          { value: avg ? `${avg} bpm` : '--', label: t('run.view.avgHr') },
          { value: peak ? `${peak} bpm` : '--', label: t('run.view.maxHr') },
        ]}
      />
      {samples.length > 1 ? (
        <AreaChart
          id="hr"
          points={samples.map((s) => ({ x: s.t, y: s.bpm }))}
          width={width}
          color={colors.danger}
          yLabel={(v) => String(Math.round(v))}
          xLabels={[0, maxT / 2, maxT].map((s) => ({ x: s, label: `${Math.round(s / 60)}'` }))}
          refLine={threshold > 0 ? { y: threshold, color: colors.danger } : null}
          testID="hr-chart"
        />
      ) : (
        <Text style={styles.caption} testID="hr-empty">
          {t('run.detail.noHeartRate')}
        </Text>
      )}
      {threshold > 0 && samples.length > 1 ? (
        <Text style={styles.caption}>{t('run.view.hrCaption', { value: threshold })}</Text>
      ) : null}
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    section: {
      gap: spacing.md,
      paddingHorizontal: spacing.screen,
      paddingVertical: spacing.xl,
      borderTopWidth: spacing.sm,
      borderTopColor: colors.chip,
      backgroundColor: colors.surface,
    },
    title: { fontFamily: fonts.bold, fontSize: fontSizes.xxl, color: colors.ink },
    summary: { flexDirection: 'row', gap: spacing.xxl },
    summaryItem: { gap: spacing.xxs },
    summaryValue: { fontFamily: fonts.semibold, fontSize: fontSizes.xxl, color: colors.ink },
    summaryLabel: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    caption: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    lapHead: {
      flexDirection: 'row',
      alignItems: 'center',
      paddingBottom: spacing.sm,
      borderBottomWidth: 1,
      borderBottomColor: colors.line,
    },
    lapHeadText: { fontFamily: fonts.medium, fontSize: fontSizes.sm, color: colors.muted },
    lapRow: { flexDirection: 'row', alignItems: 'center', minHeight: 30 },
    lapText: { fontFamily: fonts.medium, fontSize: fontSizes.base, color: colors.ink },
    colKm: { width: 48 },
    colPace: { width: 64 },
    colBar: { flex: 1, paddingRight: spacing.md },
    colHr: { width: 72, textAlign: 'right' },
    bar: { height: 16, borderRadius: radius.pill },
  });
}
