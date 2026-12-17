import { StyleSheet, View } from 'react-native';
import { colors, fonts, fontSizes, radius, spacing } from '@/constants/theme';
import { Text } from './Text';
import { useTheme } from '@/hooks/useTheme';

/**
 * Tag bo tròn (Guide → Tag và trạng thái): 13/600, đệm 5 × 12.
 * blue = Tích lũy km / Phó nhóm, orange = Thi đấu cự ly, green = Đang diễn ra, purple = Sắp diễn ra,
 * gray = Thành viên, dark = Đã kết thúc, gold = Trưởng nhóm (chữ 700), warn = Đang xem xét, danger = lỗi.
 */
export type TagTone = 'blue' | 'orange' | 'green' | 'purple' | 'gray' | 'dark' | 'gold' | 'warn' | 'danger';

export const TAG_TONES: Record<TagTone, { bg: string; fg: string }> = {
  blue: { bg: colors.primarySoft, fg: colors.primaryDark },
  orange: { bg: colors.orangeSoft, fg: colors.orangeText },
  green: { bg: colors.successSoft, fg: colors.successText },
  purple: { bg: colors.purpleSoft, fg: colors.purpleText },
  gray: { bg: colors.chip, fg: colors.muted },
  dark: { bg: colors.muted, fg: colors.white },
  gold: { bg: colors.gold, fg: colors.goldText },
  warn: { bg: colors.warnSoft, fg: colors.warnText },
  danger: { bg: colors.dangerSoft, fg: colors.dangerText },
};

export type TagProps = { label: string; tone?: TagTone; testID?: string };

export function Tag({ label, tone = 'blue', testID }: TagProps) {
  const { colors: activeColors } = useTheme();
  const c = {
    blue: { bg: activeColors.primarySoft, fg: activeColors.primaryDark },
    orange: { bg: activeColors.orangeSoft, fg: activeColors.orangeText },
    green: { bg: activeColors.successSoft, fg: activeColors.successText },
    purple: { bg: activeColors.purpleSoft, fg: activeColors.purpleText },
    gray: { bg: activeColors.chip, fg: activeColors.muted },
    dark: { bg: activeColors.muted, fg: activeColors.white },
    gold: { bg: activeColors.gold, fg: activeColors.goldText },
    warn: { bg: activeColors.warnSoft, fg: activeColors.warnText },
    danger: { bg: activeColors.dangerSoft, fg: activeColors.dangerText },
  }[tone];
  return (
    <View style={[styles.tag, { backgroundColor: c.bg }]} testID={testID}>
      <Text style={[styles.text, { color: c.fg, fontFamily: tone === 'gold' ? fonts.bold : fonts.semibold }]}>
        {label}
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  tag: {
    alignSelf: 'flex-start',
    paddingHorizontal: spacing.md,
    paddingVertical: spacing.xs + 1,
    borderRadius: radius.pill,
  },
  text: { fontSize: fontSizes.sm },
});
