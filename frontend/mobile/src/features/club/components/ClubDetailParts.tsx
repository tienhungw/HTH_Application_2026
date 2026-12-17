import type { ReactNode } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Avatar, Icon, Text, type IconName } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { formatDistanceValue, formatNumber } from '@/utils/format';
import type { ClubActivityLeaderboard } from '../types';

/**
 * Thành phần trang CLB: 3 ô số liệu (Quãng đường / Thời gian / Hoạt động), thẻ trắng có tiêu đề, bảng xếp hạng.
 */

export const hoursMinutes = (seconds: number) => {
  const s = Math.max(0, Math.floor(seconds));
  const h = Math.floor(s / 3600);
  const m = Math.floor((s % 3600) / 60);
  return h > 0 ? `${h}h ${m}m` : `${m}m`;
};

export function StatBoxes({ board, testID }: { board?: ClubActivityLeaderboard; testID?: string }) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const boxes: { icon: IconName; value: string; label: string }[] = [
    {
      icon: 'run',
      value: `${formatDistanceValue(board?.totalDistanceMeters ?? 0)} km`,
      label: t('club.activity.distance'),
    },
    { icon: 'calendar', value: hoursMinutes(board?.totalDurationSeconds ?? 0), label: t('club.page.time') },
    { icon: 'clipboard', value: formatNumber(board?.totalRuns ?? 0), label: t('club.page.activities') },
  ];
  return (
    <View style={styles.boxes} testID={testID}>
      {boxes.map((b) => (
        <View key={b.label} style={styles.box}>
          <Icon name={b.icon} size={sizes.icon + spacing.xs} color={colors.primary} />
          <Text style={styles.boxValue} numberOfLines={1} adjustsFontSizeToFit minimumFontScale={0.75}>
            {b.value}
          </Text>
          <Text style={styles.boxLabel} numberOfLines={1}>
            {b.label}
          </Text>
        </View>
      ))}
    </View>
  );
}

export function SectionCard({
  title,
  action,
  onAction,
  children,
  testID,
}: {
  title?: string;
  action?: string;
  onAction?: () => void;
  children: ReactNode;
  testID?: string;
}) {
  const styles = useStyles();
  return (
    <View style={styles.card} testID={testID}>
      {title ? (
        <View style={styles.cardHead}>
          <Text style={styles.cardTitle}>{title}</Text>
          {action && onAction ? (
            <Pressable accessibilityRole="link" onPress={onAction} hitSlop={8}>
              <Text style={styles.cardAction}>{action}</Text>
            </Pressable>
          ) : null}
        </View>
      ) : null}
      {children}
    </View>
  );
}

export function RankingTable({ board }: { board: ClubActivityLeaderboard }) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  if (board.entries.length === 0) {
    return <Text style={styles.empty}>{t('club.page.noRanking')}</Text>;
  }
  const medal = (rank: number) =>
    rank === 1 ? colors.gold : rank === 2 ? colors.offline : rank === 3 ? colors.orange : null;
  return (
    <View testID="club-ranking">
      <View style={styles.tableHead}>
        <Text style={[styles.headText, styles.rankCol]}>{t('club.page.rank')}</Text>
        <Text style={[styles.headText, styles.flex]}>{t('club.page.athlete')}</Text>
        <Text style={styles.headText}>{t('club.page.totalDistance')}</Text>
      </View>
      {board.entries.map((e) => {
        const color = medal(e.rank);
        return (
          <View key={e.user?.userId ?? e.rank} style={styles.rankRow} testID={`club-rank-${e.user?.userId}`}>
            <View style={styles.rankCol}>
              <View style={[styles.rankBadge, color ? { backgroundColor: color } : null]}>
                <Text style={[styles.rankText, color ? styles.rankTextMedal : null]}>{e.rank}</Text>
              </View>
            </View>
            <Avatar name={e.user?.displayName} uri={e.user?.avatarUrl} size={sizes.avatar - spacing.xs} />
            <View style={styles.flex}>
              <Text style={styles.rankName} numberOfLines={1}>
                {e.user?.displayName ?? ''}
              </Text>
              <Text style={styles.rankSub}>{t('club.event.runCount', { count: e.runCount })}</Text>
            </View>
            <Text style={styles.rankKm}>{`${formatDistanceValue(e.distanceMeters, 1)} km`}</Text>
          </View>
        );
      })}
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    flex: { flex: 1 },
    boxes: { flexDirection: 'row', gap: spacing.md },
    box: {
      flex: 1,
      alignItems: 'center',
      gap: spacing.xs,
      paddingVertical: spacing.lg,
      paddingHorizontal: spacing.xs,
      borderRadius: radius.card,
      borderWidth: sizes.border,
      borderColor: colors.primarySoft,
      backgroundColor: colors.surface,
    },
    boxValue: { fontFamily: fonts.bold, fontSize: fontSizes.lg, color: colors.ink },
    boxLabel: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    card: { gap: spacing.md, padding: spacing.lg, borderRadius: radius.cardLg, backgroundColor: colors.surface },
    cardHead: {
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'space-between',
      paddingBottom: spacing.md,
      borderBottomWidth: sizes.border,
      borderBottomColor: colors.line,
    },
    cardTitle: { fontFamily: fonts.bold, fontSize: fontSizes.xl, color: colors.ink },
    cardAction: { fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.primary },
    empty: {
      fontFamily: fonts.regular,
      fontSize: fontSizes.md,
      color: colors.muted,
      textAlign: 'center',
      paddingVertical: spacing.lg,
    },
    tableHead: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      paddingVertical: spacing.md,
      paddingHorizontal: spacing.sm,
      backgroundColor: colors.chip,
      borderRadius: radius.input,
    },
    headText: { fontFamily: fonts.medium, fontSize: fontSizes.sm, color: colors.ink2 },
    rankCol: { width: 44, alignItems: 'center' },
    rankRow: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      paddingVertical: spacing.md,
      paddingHorizontal: spacing.sm,
      borderBottomWidth: sizes.border,
      borderBottomColor: colors.line,
    },
    rankBadge: {
      width: 28,
      height: 28,
      borderRadius: radius.pill,
      alignItems: 'center',
      justifyContent: 'center',
      backgroundColor: colors.chip,
    },
    rankText: { fontFamily: fonts.bold, fontSize: fontSizes.sm, color: colors.ink2 },
    rankTextMedal: { color: colors.white },
    rankName: { fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.ink },
    rankSub: { fontFamily: fonts.regular, fontSize: fontSizes.xs, color: colors.muted },
    rankKm: { fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.ink },
  });
}
