import { StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { Text } from './Text';
import { useTheme } from '@/hooks/useTheme';

/**
 * Nhãn trạng thái (Guide; APP_SPEC U14):
 * - running: nền lục, chấm trắng, "Đang chạy"; paused: nền vàng, "❚❚ Đã tạm dừng"; finished: nền lam, "✓ Hoàn thành"
 *   (pill 15/700, đệm 8 × 16).
 * - online / offline: chấm 10 xanh / xám + chữ 14 (không dùng đỏ cho ngoại tuyến).
 */
export type PillStatus = 'running' | 'paused' | 'finished' | 'online' | 'offline';

export type StatusPillProps = { status: PillStatus; label?: string; testID?: string };

export function StatusPill({ status, label, testID }: StatusPillProps) {
  const { colors } = useTheme();
  const styles = useStyles();
  const { t } = useTranslation();
  const text = label ?? t(`status.${status}`);
  if (status === 'online' || status === 'offline') {
    return (
      <View style={styles.dotRow} testID={testID} accessible accessibilityLabel={text}>
        <View style={[styles.dot, { backgroundColor: status === 'online' ? colors.online : colors.offline }]} />
        <Text variant="label" weight="regular">
          {text}
        </Text>
      </View>
    );
  }
  const c = {
    running: { bg: colors.success, fg: colors.white, prefix: '' },
    paused: { bg: colors.gold, fg: colors.goldText, prefix: '❚❚ ' },
    finished: { bg: colors.primary, fg: colors.white, prefix: '✓ ' },
  }[status];
  return (
    <View style={[styles.pill, { backgroundColor: c.bg }]} testID={testID} accessible accessibilityLabel={text}>
      {status === 'running' ? <View style={[styles.pillDot, { backgroundColor: c.fg }]} /> : null}
      <Text style={[styles.pillText, { color: c.fg }]}>{`${c.prefix}${text}`}</Text>
    </View>
  );
}

function useStyles() {
  return StyleSheet.create({
    pill: {
      alignSelf: 'flex-start',
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      paddingVertical: spacing.sm,
      paddingHorizontal: spacing.lg,
      borderRadius: radius.pill,
    },
    pillDot: { width: spacing.sm, height: spacing.sm, borderRadius: radius.pill },
    pillText: { fontFamily: fonts.bold, fontSize: fontSizes.md },
    dotRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.xs + spacing.xxs },
    dot: { width: sizes.dot, height: sizes.dot, borderRadius: radius.pill },
  });
}
