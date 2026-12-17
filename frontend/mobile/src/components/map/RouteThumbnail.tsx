import { useMemo } from 'react';
import { View, type StyleProp, type ViewStyle } from 'react-native';
import Svg, { Circle, Polyline } from 'react-native-svg';
import { colors, radius } from '@/constants/theme';
import type { Position } from './geo';

/**
 * Ảnh tuyến bằng SVG (KHÔNG mở MapView): dùng trong danh sách (E3, sau này trang chủ, lịch sử, chat).
 * Chiếu [kinh độ, vĩ độ] về khung vuông có lề, giữ tỉ lệ (kinh độ nhân cos(vĩ độ)); tuyến nằm ngang / dọc / một điểm
 * không chia cho 0. Đường primary trên nền primarySoft, chấm xuất phát.
 */
export type RouteThumbnailProps = {
  coordinates: readonly Position[];
  size?: number;
  /** Lề trong khung (px). */
  padding?: number;
  style?: StyleProp<ViewStyle>;
  testID?: string;
};

const MAX_POINTS = 300; // đủ mịn cho ảnh nhỏ, tránh path quá dài

/** Toạ độ → điểm SVG "x,y" trong khung size × size. Xuất ra để test. */
export function projectToBox(coords: readonly Position[], size: number, padding: number): [number, number][] {
  if (coords.length === 0) {
    return [];
  }
  const step = Math.max(1, Math.ceil(coords.length / MAX_POINTS));
  const sampled = coords.filter((_, i) => i % step === 0 || i === coords.length - 1);
  const lats = sampled.map((c) => c[1]);
  const midLat = (Math.min(...lats) + Math.max(...lats)) / 2;
  const kx = Math.cos((midLat * Math.PI) / 180) || 1;
  const xs = sampled.map((c) => c[0] * kx);
  const ys = sampled.map((c) => c[1]);
  const minX = Math.min(...xs);
  const minY = Math.min(...ys);
  const spanX = Math.max(...xs) - minX;
  const spanY = Math.max(...ys) - minY;
  const span = Math.max(spanX, spanY);
  const inner = size - padding * 2;
  const scale = span > 0 ? inner / span : 0;
  // căn giữa theo cả hai trục
  const offX = padding + (inner - spanX * scale) / 2;
  const offY = padding + (inner - spanY * scale) / 2;
  return sampled.map((_, i) => [
    offX + ((xs[i] ?? 0) - minX) * scale,
    // SVG trục y hướng xuống: vĩ độ lớn ở trên
    offY + (spanY - ((ys[i] ?? 0) - minY)) * scale,
  ]);
}

const THUMB_SIZE = 56;

export function RouteThumbnail({ coordinates, size = THUMB_SIZE, padding, style, testID }: RouteThumbnailProps) {
  const pad = padding ?? Math.round(size * 0.12);
  const points = useMemo(() => projectToBox(coordinates, size, pad), [coordinates, size, pad]);
  const start = points[0];
  return (
    <View
      style={[{ width: size, height: size, borderRadius: radius.sm, backgroundColor: colors.primarySoft }, style]}
      testID={testID}
      accessibilityElementsHidden
      importantForAccessibility="no-hide-descendants"
    >
      <Svg width={size} height={size} viewBox={`0 0 ${size} ${size}`}>
        {points.length > 1 ? (
          <Polyline
            points={points.map(([x, y]) => `${x.toFixed(1)},${y.toFixed(1)}`).join(' ')}
            fill="none"
            stroke={colors.primary}
            strokeWidth={2.5}
            strokeLinecap="round"
            strokeLinejoin="round"
            testID={testID ? `${testID}-line` : undefined}
          />
        ) : null}
        {start ? (
          <Circle cx={start[0]} cy={start[1]} r={3} fill={colors.white} stroke={colors.ink} strokeWidth={1.5} />
        ) : null}
      </Svg>
    </View>
  );
}
