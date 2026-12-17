import type { ReactNode } from 'react';
import { ActivityIndicator, Pressable, StyleSheet, View } from 'react-native';
import Svg, { Circle, Path } from 'react-native-svg';
import { useTranslation } from 'react-i18next';
import { Icon, Text } from '@/components/ui';
import { brandColors, colors as lightColors, fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';

/** Đường kẻ "hoặc" giữa đăng nhập thường và Google/Facebook (A2). */
export function OrDivider({ label }: { label?: string } = {}) {
  const { colors } = useTheme();
  const styles = useStyles();
  const { t } = useTranslation();
  return (
    <View style={styles.or}>
      <View style={styles.line} />
      <Text variant="label" weight="regular" color={colors.muted}>
        {label ?? t('auth.login.or')}
      </Text>
      <View style={styles.line} />
    </View>
  );
}

/** Logo chữ G bốn màu của Google (viewBox 48). */
export function GoogleLogo({ size = 26 }: { size?: number }) {
  return (
    <Svg width={size} height={size} viewBox="0 0 48 48" accessibilityElementsHidden importantForAccessibility="no">
      <Path
        fill={brandColors.googleRed}
        d="M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z"
      />
      <Path
        fill={brandColors.googleBlue}
        d="M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z"
      />
      <Path
        fill={brandColors.googleYellow}
        d="M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z"
      />
      <Path
        fill={brandColors.googleGreen}
        d="M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z"
      />
    </Svg>
  );
}

/** Logo tròn chữ f của Facebook (viewBox 24). */
export function FacebookLogo({ size = 28 }: { size?: number }) {
  return (
    <Svg width={size} height={size} viewBox="0 0 24 24" accessibilityElementsHidden importantForAccessibility="no">
      <Circle cx={12} cy={12} r={12} fill={brandColors.facebook} />
      <Path
        fill={lightColors.white}
        d="M16.67 15.47 17.2 12h-3.33V9.75c0-.95.47-1.88 1.96-1.88h1.51V4.92s-1.37-.23-2.69-.23c-2.74 0-4.53 1.66-4.53 4.67V12H7.08v3.47h3.05v8.39a12.1 12.1 0 0 0 3.75 0v-8.39z"
      />
    </Svg>
  );
}

/**
 * Nút chọn phương thức đăng nhập (A1): nền trắng, viền nhạt, icon/logo ghim bên trái, chữ ở giữa. Cao 56, bo 12.
 */
export function AuthMethodButton({
  title,
  icon,
  onPress,
  disabled = false,
  loading = false,
  testID,
}: {
  title: string;
  icon: ReactNode;
  onPress: () => void;
  disabled?: boolean;
  loading?: boolean;
  testID?: string;
}) {
  const styles = useStyles();
  const { colors } = useTheme();
  const inactive = disabled || loading;
  return (
    <Pressable
      testID={testID}
      accessibilityRole="button"
      accessibilityLabel={title}
      accessibilityState={{ disabled: inactive, busy: loading }}
      disabled={inactive}
      onPress={inactive ? undefined : onPress}
      style={({ pressed }) => [styles.method, inactive && styles.methodInactive, pressed && styles.methodPressed]}
    >
      <View style={styles.methodIcon}>{loading ? <ActivityIndicator color={colors.primary} /> : icon}</View>
      <Text style={styles.methodTitle} numberOfLines={1}>
        {title}
      </Text>
      <View style={styles.methodIcon} />
    </Pressable>
  );
}

/** Ô tích vuông + nội dung bên phải (A3 "Tôi đã đọc và đồng ý..."). Vùng chạm cả hàng. */
export function Checkbox({
  checked,
  onChange,
  children,
  testID,
}: {
  checked: boolean;
  onChange: (next: boolean) => void;
  children: ReactNode;
  testID?: string;
}) {
  const styles = useStyles();
  const { colors } = useTheme();
  return (
    <Pressable
      testID={testID}
      accessibilityRole="checkbox"
      accessibilityState={{ checked }}
      onPress={() => onChange(!checked)}
      style={styles.checkRow}
    >
      <View style={[styles.checkBox, checked && styles.checkBoxOn]}>
        {checked ? <Icon name="check" size={sizes.iconSm - spacing.xs} color={colors.white} /> : null}
      </View>
      <View style={styles.flex}>{children}</View>
    </Pressable>
  );
}

/** Lỗi chung của form (không thuộc ô nào), hiện dưới form. */
export function FormError({ message, testID = 'form-error' }: { message?: string | null; testID?: string }) {
  const { colors } = useTheme();
  if (!message) {
    return null;
  }
  return (
    <Text variant="bodySm" color={colors.dangerText} accessibilityLiveRegion="polite" testID={testID}>
      {message}
    </Text>
  );
}

/** Chữ bấm được màu lam (link "Quên mật khẩu?", "Tạo tài khoản"); vùng chạm tối thiểu 44. */
export function TextLink({
  children,
  onPress,
  testID,
  align = 'flex-start',
  size = fontSizes.base,
}: {
  children: ReactNode;
  onPress: () => void;
  testID?: string;
  align?: 'flex-start' | 'flex-end' | 'center';
  size?: number;
}) {
  const styles = useStyles();
  return (
    <Pressable
      testID={testID}
      accessibilityRole="link"
      onPress={onPress}
      hitSlop={spacing.xs}
      style={[styles.link, { alignSelf: align }]}
    >
      <Text style={[styles.linkText, { fontSize: size }]}>{children}</Text>
    </Pressable>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    or: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    line: { flex: 1, height: sizes.border, backgroundColor: colors.line },
    link: { minHeight: sizes.touch, justifyContent: 'center' },
    linkText: { color: colors.primary, fontFamily: fonts.semibold },
    method: {
      height: sizes.buttonLg + spacing.xs,
      flexDirection: 'row',
      alignItems: 'center',
      paddingHorizontal: spacing.xl,
      borderRadius: radius.input,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
    },
    methodInactive: { opacity: 0.6 },
    flex: { flex: 1 },
    checkRow: { flexDirection: 'row', alignItems: 'flex-start', gap: spacing.md, minHeight: sizes.touch },
    checkBox: {
      width: sizes.iconSm + spacing.xs,
      height: sizes.iconSm + spacing.xs,
      marginTop: spacing.xxs,
      borderRadius: spacing.sm - spacing.xxs,
      borderWidth: sizes.borderStrong,
      borderColor: colors.inputBorder,
      backgroundColor: colors.surface,
      alignItems: 'center',
      justifyContent: 'center',
    },
    checkBoxOn: { backgroundColor: colors.primary, borderColor: colors.primary },
    methodPressed: { backgroundColor: colors.chip },
    methodIcon: { width: sizes.icon + spacing.sm, alignItems: 'center', justifyContent: 'center' },
    methodTitle: {
      flex: 1,
      textAlign: 'center',
      fontFamily: fonts.semibold,
      fontSize: fontSizes.lg,
      color: colors.ink,
    },
  });
}
