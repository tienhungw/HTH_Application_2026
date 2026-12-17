import { useMemo, useState } from 'react';
import { ActivityIndicator, FlatList, StyleSheet } from 'react-native';
import { router, useLocalSearchParams } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { ErrorState, Screen, Text } from '@/components/ui';
import { spacing } from '@/constants/theme';
import { getErrorMessage } from '@/lib/errors';
import { useSession } from '@/stores/session';
import { useClubDetail } from '@/features/club';
import { useClubRanking } from '../hooks';
import { MyRankBar, PeriodTabs, Podium, RankingRow } from '../components/ClubRankingParts';
import type { ClubRankingPeriod } from '../api';
import { useTheme } from '@/hooks/useTheme';

export function ClubRankingScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const { clubId = '' } = useLocalSearchParams<{ clubId: string }>();
  const [period, setPeriod] = useState<ClubRankingPeriod>('WEEK');
  const userId = useSession((s) => s.account?.id);
  const club = useClubDetail(clubId);
  const ranking = useClubRanking(clubId, period);
  const mine = ranking.data?.find((row) => row.userId === userId);
  const top = ranking.data?.slice(0, 3) ?? [];
  const rest = useMemo(() => ranking.data?.filter((row) => row.rank > 3) ?? [], [ranking.data]);
  return (
    <Screen title={club.data?.name ?? t('club.ranking.title')} testID="club-ranking-screen">
      <PeriodTabs value={period} onChange={setPeriod} />
      {ranking.isPending ? (
        <ActivityIndicator style={styles.loading} color={colors.primary} />
      ) : ranking.isError ? (
        <ErrorState
          title={t('club.ranking.loadError')}
          message={getErrorMessage(ranking.error)}
          actionLabel={t('common.retry')}
          onAction={() => void ranking.refetch()}
          secondaryLabel={t('common.back')}
          onSecondary={() => router.back()}
        />
      ) : (
        <>
          {top.length ? (
            <Podium rows={top} />
          ) : (
            <Text variant="bodySm" align="center">
              {t('club.ranking.empty')}
            </Text>
          )}
          <FlatList
            data={rest}
            keyExtractor={(row) => row.userId}
            renderItem={({ item }) => <RankingRow row={item} />}
            testID="club-ranking-rest"
          />
        </>
      )}
      <MyRankBar row={mine} />
    </Screen>
  );
}

function useStyles() {
  return StyleSheet.create({ loading: { marginTop: spacing.xxl } });
}
