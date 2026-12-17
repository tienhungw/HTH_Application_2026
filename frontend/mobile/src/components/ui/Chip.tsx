import { Pressable, StyleSheet } from 'react-native';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { Text } from './Text';

/**
 * Nút chọn dạng viên thuốc (B2 tiền sử bệnh, B3 mối quan hệ):
 * - tone primary (B2): chọn → nền lam, chữ trắng đậm, có dấu ✓; chưa chọn → nền trắng viền inputBorder.
 * - tone dark (B3): chọn → nền mực, chữ trắng.
 * - dashed: viền nét đứt nền trong (B2 "+ Bệnh khác" khi chưa chọn).
 * size sm cao 36 (B2), md cao 40 (B3).
 */
export type ChipProps = {
  label: string;
  selected?: boolean;
  onPress?: () => void;
  tone?: 'primary' | 'dark' | 'success' | 'warn';
  dashed?: boolean;
  size?: 'sm' | 'md';
  disabled?: boolean;
  testID?: string;
};

const CHIP_HEIGHT = { sm: 36, md: 40 } as const; // B2, B3

/** Màu khi chọn: success (E7 nhãn tích cực), warn (E7 nhãn tiêu cực, E8-RunDetail "Đông người"). */
export function Chip({
  label,
  selected = false,
  onPress,
  tone = 'primary',
  dashed = false,
  size = 'sm',
  disabled = false,
  testID,
}: ChipProps) {
  const { colors } = useTheme();
  const styles = useStyles();
  const selectedColors = {
    primary: { bg: colors.primary, border: colors.primary, fg: colors.white },
    dark: { bg: colors.ink, border: colors.ink, fg: colors.white },
    success: { bg: colors.successSoft, border: colors.success, fg: colors.successText },
    warn: { bg: colors.warnSoft, border: colors.warn, fg: colors.warnText },
  };
  const sel = selectedColors[tone];
  return (
    <Pressable
      accessibilityRole="checkbox"
      accessibilityState={{ checked: selected, disabled }}
      accessibilityLabel={label}
      disabled={disabled}
      onPress={disabled ? undefined : onPress}
      hitSlop={(sizes.touch - CHIP_HEIGHT[size]) / 2}
      testID={testID}
      style={({ pressed }) => [
        styles.chip,
        { height: CHIP_HEIGHT[size], paddingHorizontal: size === 'sm' ? spacing.md : spacing.md + spacing.xxs },
        selected ? { backgroundColor: sel.bg, borderColor: sel.border } : dashed ? styles.dashed : styles.idle,
        disabled && styles.disabled,
        pressed && styles.pressed,
      ]}
    >
      <Text
        style={[
          styles.text,
          selected && { color: sel.fg, fontFamily: tone === 'primary' ? fonts.semibold : fonts.medium },
        ]}
      >
        {selected && tone === 'primary' ? `✓ ${label}` : label}
      </Text>
    </Pressable>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    chip: {
      borderRadius: radius.pill,
      borderWidth: sizes.border,
      alignItems: 'center',
      justifyContent: 'center',
    },
    idle: { backgroundColor: colors.surface, borderColor: colors.inputBorder },
    dashed: { backgroundColor: 'transparent', borderColor: colors.offline, borderStyle: 'dashed' },
    disabled: { opacity: 0.5 },
    pressed: { opacity: 0.85 },
    text: { fontFamily: fonts.regular, fontSize: fontSizes.base, color: colors.ink },
  });
}
