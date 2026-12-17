import { StyleSheet, View, type StyleProp, type ViewStyle } from 'react-native';
import { fontSizes, kpiColors, radius, shadows, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { NumberText, Text } from './Text';

/**
 * Thẻ số liệu (Guide; APP_SPEC U3): nền trắng, bo 14, vạch trái 6 theo chỉ số (km lam, tuần cam, buổi lục, kcal tím),
 * số Barlow Condensed 36/700, nhãn 13/600 muted, căn giữa.
 */
export type KpiKind = keyof typeof kpiColors;

export type KpiCardProps = {
  kind: KpiKind;
  /** Số đã định dạng (utils/format: "128,5", "8.420"). */
  value: string;
  label: string;
  style?: StyleProp<ViewStyle>;
  testID?: string;
};

export function KpiCard({ kind, value, label, style, testID }: KpiCardProps) {
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const barColor = {
    km: colors.primary,
    week: colors.orange,
    sessions: colors.success,
    kcal: colors.purple,
  }[kind];
  return (
    <View
      testID={testID}
      accessible
      accessibilityLabel={`${value} ${label}`}
      style={[styles.card, { borderLeftColor: barColor }, style]}
    >
      <NumberText value={value} size={fontSizes.numMd} />
      <Text variant="caption" weight="semibold" color={colors.muted} numberOfLines={2} style={styles.label}>
        {label}
      </Text>
    </View>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    card: {
      backgroundColor: colors.surface,
      borderRadius: radius.card,
      borderLeftWidth: sizes.kpiBar,
      padding: spacing.md,
      alignItems: 'center',
      ...shadows.card,
    },
    // 2 dòng: thẻ hẹp (3 thẻ một hàng) không cắt mất chữ như "phút ước tí…"
    label: { marginTop: spacing.xs, textAlign: 'center' },
  });
