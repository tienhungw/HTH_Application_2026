import { useWindowDimensions } from 'react-native';
import Svg, { Line, Rect, Text as SvgText } from 'react-native-svg';
import { fonts, fontSizes, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { formatNumber } from '@/utils/format';

/**
 * Tiến trình ở trang cá nhân (danh sách thống kê dùng StatsList của feature run).
 * - ProgressChart: biểu đồ cột quãng đường theo ngày (tuần: T2…CN; tháng: ngày 1…cuối tháng), trục y ghi "x km".
 */

const CHART_H = 220;
const AXIS_W = 44;
const LABEL_H = 24;
const TOP = 10;

/** Làm tròn mốc trên cùng của trục y lên số "đẹp" (2, 4, 5, 10, 20…), tối thiểu 2 km như mẫu. */
function niceMax(maxKm: number): number {
  if (maxKm <= 2) return 2;
  const pow = 10 ** Math.floor(Math.log10(maxKm));
  for (const step of [1, 2, 2.5, 5, 10]) {
    if (step * pow >= maxKm) return step * pow;
  }
  return 10 * pow;
}

export function ProgressChart({
  values,
  labels,
  testID,
}: {
  /** km theo từng ngày */
  values: readonly number[];
  /** nhãn trục x, null = không vẽ */
  labels: readonly (string | null)[];
  testID?: string;
}) {
  const { colors } = useTheme();
  const { width } = useWindowDimensions();
  const w = width - spacing.screen * 2;
  const plotW = w - AXIS_W;
  const plotH = CHART_H - LABEL_H - TOP;
  const top = niceMax(Math.max(0, ...values));
  const n = Math.max(1, values.length);
  const slot = plotW / n;
  const barW = Math.max(3, Math.min(22, slot * 0.55));
  const y = (km: number) => TOP + plotH - (km / top) * plotH;
  const ticks = [0, top / 2, top];
  return (
    <Svg width={w} height={CHART_H} testID={testID}>
      {ticks.map((tick) => (
        <Line
          key={`g${tick}`}
          x1={AXIS_W}
          x2={w}
          y1={y(tick)}
          y2={y(tick)}
          stroke={colors.line}
          strokeWidth={sizes.border}
        />
      ))}
      <Line x1={AXIS_W} x2={AXIS_W} y1={TOP} y2={TOP + plotH} stroke={colors.line} strokeWidth={sizes.border} />
      {ticks.map((tick) => (
        <SvgText
          key={`t${tick}`}
          x={0}
          y={y(tick) + 4}
          fontFamily={fonts.regular}
          fontSize={fontSizes.sm}
          fill={colors.muted}
        >
          {`${formatNumber(tick, tick % 1 === 0 ? 0 : 1)} km`}
        </SvgText>
      ))}
      {values.map((v, i) =>
        v > 0 ? (
          <Rect
            key={`b${i}`}
            x={AXIS_W + slot * i + (slot - barW) / 2}
            y={y(v)}
            width={barW}
            height={Math.max(2, TOP + plotH - y(v))}
            rx={Math.min(4, barW / 2)}
            fill={colors.primary}
          />
        ) : null,
      )}
      {labels.map((label, i) =>
        label ? (
          <SvgText
            key={`l${i}`}
            // Nhãn cuối sát mép phải: neo cuối chữ để không bị cắt
            x={i === labels.length - 1 && slot < 24 ? w - 1 : AXIS_W + slot * i + slot / 2}
            y={CHART_H - 4}
            textAnchor={i === labels.length - 1 && slot < 24 ? 'end' : 'middle'}
            fontFamily={fonts.regular}
            fontSize={fontSizes.sm}
            fill={colors.muted}
          >
            {label}
          </SvgText>
        ) : null,
      )}
    </Svg>
  );
}
