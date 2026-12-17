import { StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Avatar, Chip, Text } from '@/components/ui';
import { spacing } from '@/constants/theme';
import { podiumOrder, type ClubRankingPeriod, type ClubRankingRow } from '../api';
import { useTheme } from '@/hooks/useTheme';

export function PeriodTabs({
  value,
  onChange,
}: {
  value: ClubRankingPeriod;
  onChange: (period: ClubRankingPeriod) => void;
}) {
  const styles = useStyles();
  const { t } = useTranslation();
  return (
    <View style={styles.row}>
      {(['WEEK', 'MONTH'] as const).map((period) => (
        <Chip
          key={period}
          label={t(`club.ranking.period.${period}`)}
          selected={value === period}
          onPress={() => onChange(period)}
          testID={`ranking-period-${period}`}
        />
      ))}
    </View>
  );
}

export function Podium({ rows }: { rows: ClubRankingRow[] }) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const ordered = podiumOrder(rows);
  return (
    <View style={styles.podium} testID="club-ranking-podium">
      {ordered.map((row) => (
        <View
          key={row.userId}
          style={[styles.podiumPerson, row.rank === 1 && styles.firstPlace]}
          testID={`podium-${row.rank}`}
        >
          <Text variant="title" color={row.rank === 1 ? colors.goldText : colors.muted}>
            {row.rank === 1 ? '🥇' : row.rank === 2 ? '🥈' : '🥉'}
          </Text>
          <Avatar uri={row.avatarUrl} name={row.name} size={row.rank === 1 ? 64 : 52} />
          <Text variant="caption" weight="semibold" numberOfLines={1}>
            {row.name}
          </Text>
          <Text variant="caption" color={colors.primaryDark}>
            {row.distanceKm.toFixed(1)} km
          </Text>
          <Text variant="overline">{t('club.ranking.rank', { rank: row.rank })}</Text>
        </View>
      ))}
    </View>
  );
}

export function RankingRow({ row }: { row: ClubRankingRow }) {
  const styles = useStyles();
  const { colors } = useTheme();
  return (
    <View style={styles.rankRow} testID={`club-ranking-row-${row.rank}`}>
      <Text variant="body" weight="bold" style={styles.rankNumber}>
        {row.rank}
      </Text>
      <Avatar uri={row.avatarUrl} name={row.name} />
      <Text variant="body" style={styles.name} numberOfLines={1}>
        {row.name}
      </Text>
      <Text variant="body" weight="bold" color={colors.primaryDark}>
        {row.distanceKm.toFixed(1)} km
      </Text>
    </View>
  );
}

export function MyRankBar({ row }: { row?: ClubRankingRow }) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  return (
    <View style={styles.myBar} testID="my-rank-bar">
      <Text variant="label" color={colors.primaryDark}>
        {t('club.event.you')}
      </Text>
      <Text variant="body" weight="bold" color={colors.primaryDark}>
        {row ? t('club.ranking.rankDistance', { rank: row.rank, km: row.distanceKm.toFixed(1) }) : '—'}
      </Text>
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    row: { flexDirection: 'row', gap: spacing.sm },
    podium: {
      flexDirection: 'row',
      alignItems: 'flex-end',
      justifyContent: 'center',
      gap: spacing.md,
      paddingVertical: spacing.xl,
    },
    podiumPerson: {
      width: '28%',
      alignItems: 'center',
      gap: spacing.xs,
      backgroundColor: colors.surface,
      borderRadius: 14,
      paddingVertical: spacing.md,
      paddingHorizontal: spacing.xs,
    },
    firstPlace: { minHeight: 204, backgroundColor: colors.warnSoft },
    rankRow: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      backgroundColor: colors.surface,
      borderRadius: 14,
      padding: spacing.md,
      marginBottom: spacing.xs,
    },
    rankNumber: { width: 28, textAlign: 'center' },
    name: { flex: 1 },
    myBar: {
      flexDirection: 'row',
      justifyContent: 'space-between',
      padding: spacing.md,
      backgroundColor: colors.primarySoft,
      borderTopWidth: 2,
      borderColor: colors.primary,
    },
  });
}
