import { useEffect, useRef, useState, type ReactNode } from 'react';
import { Animated, Easing, Pressable, StyleSheet, View, type StyleProp, type ViewStyle } from 'react-native';
import Svg, { Circle } from 'react-native-svg';
import { ImpactFeedbackStyle, NotificationFeedbackType, impactAsync, notificationAsync } from 'expo-haptics';
import { radius, spacing } from '@/constants/theme';

/**
 * Nút phải NHẤN GIỮ mới chạy (Main.dc.html: "Kết thúc · giữ 1 giây", "SOS · giữ 2 giây"): vòng tiến độ chạy đủ holdMs
 * thì rung mạnh và gọi onComplete; thả tay sớm thì hủy. Chạm nhanh không làm gì (tránh bấm nhầm khi đang chạy).
 */
export type HoldButtonProps = {
  holdMs: number;
  onComplete: () => void;
  ringColor: string;
  strong?: boolean;
  disabled?: boolean;
  accessibilityLabel: string;
  style?: StyleProp<ViewStyle>;
  children: ReactNode;
  testID?: string;
};

const RING = 26;
const STROKE = 3;
const R = (RING - STROKE) / 2;
const CIRC = 2 * Math.PI * R;
const AnimatedCircle = Animated.createAnimatedComponent(Circle);

export function HoldButton({
  holdMs,
  onComplete,
  ringColor,
  strong = false,
  disabled = false,
  accessibilityLabel,
  style,
  children,
  testID,
}: HoldButtonProps) {
  const [progress] = useState(() => new Animated.Value(0));
  const timer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const [holding, setHolding] = useState(false);

  const cancel = () => {
    if (timer.current) {
      clearTimeout(timer.current);
      timer.current = null;
    }
    setHolding(false);
    progress.stopAnimation();
    progress.setValue(0);
  };

  useEffect(
    () => () => {
      if (timer.current) {
        clearTimeout(timer.current);
      }
    },
    [],
  );

  const start = () => {
    if (disabled) {
      return;
    }
    setHolding(true);
    void impactAsync(ImpactFeedbackStyle.Light).catch(() => undefined);
    Animated.timing(progress, { toValue: 1, duration: holdMs, easing: Easing.linear, useNativeDriver: false }).start();
    timer.current = setTimeout(() => {
      timer.current = null;
      setHolding(false);
      progress.setValue(0);
      void (strong ? notificationAsync(NotificationFeedbackType.Error) : impactAsync(ImpactFeedbackStyle.Heavy)).catch(
        () => undefined,
      );
      onComplete();
    }, holdMs);
  };

  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={accessibilityLabel}
      accessibilityState={{ disabled, busy: holding }}
      onPressIn={start}
      onPressOut={() => {
        if (timer.current) {
          cancel();
        }
      }}
      style={style}
      testID={testID}
    >
      <View style={styles.inner}>
        {holding ? (
          <Svg width={RING} height={RING} style={styles.ring}>
            <AnimatedCircle
              cx={RING / 2}
              cy={RING / 2}
              r={R}
              stroke={ringColor}
              strokeWidth={STROKE}
              fill="none"
              strokeDasharray={`${CIRC} ${CIRC}`}
              strokeDashoffset={progress.interpolate({ inputRange: [0, 1], outputRange: [CIRC, 0] })}
              strokeLinecap="round"
              rotation={-90}
              origin={`${RING / 2}, ${RING / 2}`}
            />
          </Svg>
        ) : null}
        {children}
      </View>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  inner: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: spacing.xxs, borderRadius: radius.card },
  ring: { position: 'absolute', top: spacing.xs, right: spacing.xs },
});
