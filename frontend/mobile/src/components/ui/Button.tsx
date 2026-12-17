import { ActivityIndicator, Pressable, StyleSheet, View, type StyleProp, type ViewStyle } from 'react-native';
import { colors, fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { Text } from './Text';
import { useTheme } from '@/hooks/useTheme';

/**
 * Nút (Guide; A2; States):
 * - primary: nền lam, chữ trắng 16/600.
 * - secondary: nền trắng, viền inputBorder, chữ ink 16/500 ("Tiếp tục với Google" A2).
 * - outline: viền mực 1.5, chữ ink 16/600 ("Tạo tài khoản" A1).
 * - danger-outline: nền trắng, viền đỏ 2, chữ đỏ 700. CHỈ cho SOS và thao tác xóa.
 * - disabled: nền disabledBg, chữ disabledText (A4 "Xác nhận"); disabled={true} ở biến thể nào cũng hiện kiểu này.
 * Cao 50 (52 qua `size="lg"`), bo 12. loading: hiện vòng quay, không bấm được.
 */
export type ButtonVariant = 'primary' | 'secondary' | 'outline' | 'danger-outline' | 'disabled';

const VARIANTS: Record<ButtonVariant, { bg: string; fg: string; border?: string; borderWidth?: number; font: string }> =
  {
    primary: { bg: colors.primary, fg: colors.white, font: fonts.semibold },
    secondary: {
      bg: colors.surface,
      fg: colors.ink,
      border: colors.inputBorder,
      borderWidth: sizes.border,
      font: fonts.medium,
    },
    // Viền mực 1.5, nền trong suốt: "Tạo tài khoản" (A1), "Kết thúc" (E5)
    outline: {
      bg: 'transparent',
      fg: colors.ink,
      border: colors.ink,
      borderWidth: sizes.borderStrong,
      font: fonts.semibold,
    },
    'danger-outline': {
      bg: colors.surface,
      fg: colors.danger,
      border: colors.danger,
      borderWidth: sizes.borderDanger,
      font: fonts.bold,
    },
    disabled: { bg: colors.disabledBg, fg: colors.disabledText, font: fonts.semibold },
  };

export type ButtonProps = {
  title: string;
  onPress?: () => void;
  variant?: ButtonVariant;
  disabled?: boolean;
  loading?: boolean;
  size?: 'md' | 'lg';
  style?: StyleProp<ViewStyle>;
  accessibilityLabel?: string;
  testID?: string;
};

export function Button({
  title,
  onPress,
  variant = 'primary',
  disabled = false,
  loading = false,
  size = 'md',
  style,
  accessibilityLabel,
  testID,
}: ButtonProps) {
  const { colors: activeColors, isDark } = useTheme();
  const inactive = disabled || variant === 'disabled' || loading;
  const base = disabled || variant === 'disabled' ? VARIANTS.disabled : VARIANTS[variant];
  const v = isDark
    ? {
        ...base,
        bg:
          disabled || variant === 'disabled'
            ? activeColors.disabledBg
            : variant === 'primary'
              ? activeColors.primary
              : activeColors.surface,
        fg:
          disabled || variant === 'disabled'
            ? activeColors.disabledText
            : variant === 'primary'
              ? activeColors.white
              : variant === 'danger-outline'
                ? activeColors.danger
                : activeColors.ink,
        border:
          variant === 'danger-outline'
            ? activeColors.danger
            : variant === 'outline'
              ? activeColors.ink
              : activeColors.inputBorder,
      }
    : base;
  // Nút hẹp (hai nút trong hộp thoại): một dòng, canh giữa, co chữ nhẹ thay vì xuống dòng
  const label = (
    <Text
      style={[styles.title, { color: v.fg, fontFamily: v.font }]}
      numberOfLines={1}
      adjustsFontSizeToFit
      minimumFontScale={0.75}
    >
      {title}
    </Text>
  );
  return (
    <Pressable
      testID={testID}
      accessibilityRole="button"
      accessibilityLabel={accessibilityLabel ?? title}
      accessibilityState={{ disabled: inactive, busy: loading }}
      disabled={inactive}
      onPress={inactive ? undefined : onPress}
      style={({ pressed }) => [
        styles.base,
        {
          height: size === 'lg' ? sizes.buttonLg : sizes.button,
          backgroundColor: v.bg,
          borderColor: v.border,
          borderWidth: v.borderWidth ?? 0,
        },
        pressed && !inactive ? styles.pressed : null,
        style,
      ]}
    >
      {loading ? (
        <View style={styles.row}>
          <ActivityIndicator color={v.fg} testID={testID ? `${testID}-loading` : undefined} />
          {label}
        </View>
      ) : (
        label
      )}
    </Pressable>
  );
}

const styles = StyleSheet.create({
  base: {
    borderRadius: radius.input,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: spacing.lg,
    minWidth: sizes.touch,
  },
  pressed: { opacity: 0.85 },
  row: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
  title: { fontSize: fontSizes.lg, textAlign: 'center', flexShrink: 1 },
});
