import { View } from 'react-native';
import Svg, { Line, Rect, Text as SvgText } from 'react-native-svg';
import { fonts } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';

/**
 * Biểu đồ cột nhỏ bằng react-native-svg (E10 "Quãng đường mỗi ngày", dùng lại ở nơi khác): trục y mặc định 0 / 5 / 10,
 * tự giãn theo bước 5 khi giá trị lớn hơn; cột cao nhất tô cam kèm số; tất cả bằng 0 không chia cho 0.
 */
export type BarChartProps = {
  values: readonly number[];
  /** Nhãn trục x (để trống phần tử nào thì không vẽ nhãn đó). */
  labels?: readonly (string | null)[];
  width: number;
  height?: number;
  /** Định dạng số trên cột cao nhất. */
  formatValue?: (v: number) => string;
  testID?: string;
};

const AXIS_W = 24;
const LABEL_H = 16;
const TOP = 14;

/** Trục y: [0, 5, 10] hoặc giãn theo bội số của 5 (luôn 3 vạch). */
export function chartScale(values: readonly number[]): { max: number; ticks: number[] } {
  const peak = Math.max(0, ...values.filter((v) => Number.isFinite(v)));
  const max = peak <= 10 ? 10 : Math.ceil(peak / 10) * 10;
  return { max, ticks: [0, max / 2, max] };
}

/** Chỉ số cột cao nhất (> 0), không có thì null. */
export function peakIndex(values: readonly number[]): number | null {
  let best: number | null = null;
  values.forEach((v, i) => {
    if (v > 0 && (best === null || v > (values[best] ?? 0))) {
      best = i;
    }
  });
  return best;
}

export function BarChart({ values, labels, width, height = 150, formatValue = String, testID }: BarChartProps) {
  const { colors } = useTheme();
  const { max, ticks } = chartScale(values);
  const peak = peakIndex(values);
  const plotW = Math.max(1, width - AXIS_W);
  const plotH = height - TOP - LABEL_H;
  const slot = plotW / Math.max(1, values.length);
  const barW = Math.max(2, Math.min(18, slot * 0.6));
  const y = (v: number) => TOP + plotH - (max > 0 ? (v / max) * plotH : 0);

  return (
    <View testID={testID}>
      <Svg width={width} height={height}>
        {ticks.map((tick) => (
          <Line
            key={`g${tick}`}
            x1={AXIS_W}
            x2={width}
            y1={y(tick)}
            y2={y(tick)}
            stroke={colors.line}
            strokeWidth={1}
          />
        ))}
        {ticks.map((tick) => (
          <SvgText
            key={`t${tick}`}
            x={AXIS_W - 4}
            y={y(tick) + 3}
            fontSize={10}
            fill={colors.muted}
            textAnchor="end"
            fontFamily={fonts.regular}
          >
            {String(tick)}
          </SvgText>
        ))}
        {values.map((v, i) => {
          const h = TOP + plotH - y(Math.max(0, v));
          const x = AXIS_W + i * slot + (slot - barW) / 2;
          return (
            <Rect
              key={`b${i}`}
              x={x}
              y={y(Math.max(0, v))}
              width={barW}
              height={Math.max(0, h)}
              rx={2}
              fill={i === peak ? colors.orange : colors.primary}
              testID={i === peak ? `${testID ?? 'bar'}-peak` : undefined}
            />
          );
        })}
        {peak !== null ? (
          <SvgText
            x={AXIS_W + peak * slot + slot / 2}
            y={y(values[peak] ?? 0) - 3}
            fontSize={10}
            fill={colors.orangeText}
            textAnchor="middle"
            fontFamily={fonts.semibold}
          >
            {formatValue(values[peak] ?? 0)}
          </SvgText>
        ) : null}
        {(labels ?? []).map((label, i) =>
          label ? (
            <SvgText
              key={`l${i}`}
              x={AXIS_W + i * slot + slot / 2}
              y={height - 3}
              fontSize={10}
              fill={colors.muted}
              textAnchor="middle"
              fontFamily={fonts.regular}
            >
              {label}
            </SvgText>
          ) : null,
        )}
      </Svg>
    </View>
  );
}
