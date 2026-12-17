import { StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Icon, Text, type IconName } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { formatDistanceValue, formatNumber } from '@/utils/format';
import type { RunStatistics } from '../types';

/** Giây → "2h 18m" / "45m". */
export const hoursMinutes = (seconds: number) => {
  const s = Math.max(0, Math.floor(seconds));
  const h = Math.floor(s / 3600);
  const m = Math.floor((s % 3600) / 60);
  return h > 0 ? `${h}h ${m}m` : `${m}m`;
};

/**
 * Số liệu thống kê một kỳ dạng danh sách gọn (icon · tên chỉ số · giá trị).
 * Dùng chung cho tab Thống kê (Lịch sử và thống kê) và trang Cá nhân.
 * Tốc độ trung bình tính theo km/h (`averageSpeedKmh`), không dùng nhịp độ.
 */
export function StatsList({ stats, testID = 'stats-list' }: { stats: RunStatistics; testID?: string }) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const rows: { icon: IconName; label: string; value: string; color: string; id: string }[] = [
    {
      id: 'distance',
      icon: 'run',
      label: t('run.stats.list.distance'),
      value: `${formatDistanceValue(stats.distanceMeters ?? 0, 1)} km`,
      color: colors.primary,
    },
    {
      id: 'runs',
      icon: 'clipboard',
      label: t('run.stats.list.runs'),
      value: formatNumber(stats.runCount ?? 0),
      color: colors.success,
    },
    {
      id: 'time',
      icon: 'calendar',
      label: t('run.stats.list.time'),
      value: hoursMinutes(stats.activeDurationSeconds ?? 0),
      color: colors.orange,
    },
    {
      id: 'kcal',
      icon: 'heart',
      label: t('run.stats.list.kcal'),
      value: `${formatNumber(Math.round(stats.calories ?? 0))} kcal`,
      color: colors.purple,
    },
    {
      id: 'speed',
      icon: 'medal',
      label: t('run.stats.list.avgSpeed'),
      value: stats.averageSpeedKmh ? `${formatNumber(stats.averageSpeedKmh, 1)} km/h` : '--',
      color: colors.success,
    },
    {
      id: 'longest',
      icon: 'chart',
      label: t('run.stats.list.longest'),
      value: `${formatDistanceValue(stats.longestRunMeters ?? 0, 1)} km`,
      color: colors.primary,
    },
  ];
  return (
    <View style={styles.list} testID={testID}>
      {rows.map((row, i) => (
        <View key={row.id} style={[styles.row, i > 0 && styles.rowDivider]} testID={`${testID}-${row.id}`}>
          <View style={[styles.iconDot, { backgroundColor: colors.chip }]}>
            <Icon name={row.icon} size={sizes.iconSm - spacing.xxs} color={row.color} />
          </View>
          <Text style={styles.rowLabel}>{row.label}</Text>
          <Text style={styles.rowValue}>{row.value}</Text>
        </View>
      ))}
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    list: {
      marginHorizontal: spacing.screen,
      paddingHorizontal: spacing.lg,
      borderRadius: radius.card,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
    },
    row: { flexDirection: 'row', alignItems: 'center', gap: spacing.md, minHeight: 48 },
    rowDivider: { borderTopWidth: sizes.border, borderTopColor: colors.line },
    iconDot: { width: 30, height: 30, borderRadius: radius.pill, alignItems: 'center', justifyContent: 'center' },
    rowLabel: { flex: 1, fontFamily: fonts.regular, fontSize: fontSizes.md, color: colors.ink2 },
    rowValue: { fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.ink },
  });
}
