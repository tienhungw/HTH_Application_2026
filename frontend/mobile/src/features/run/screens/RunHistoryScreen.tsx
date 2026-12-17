import { useMemo, useState } from 'react';
import { ActivityIndicator, Pressable, RefreshControl, ScrollView, SectionList, StyleSheet, View } from 'react-native';
import { router, useLocalSearchParams } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { Button, ErrorState, Header, Screen, Text } from '@/components/ui';
import { fonts, fontSizes, sizes, spacing } from '@/constants/theme';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { vnDateString } from '@/utils/vnTime';
import { DailyDistanceChart, HistoryRow, MonthHeader, PeriodSwitcher } from '../components/HistoryParts';
import { StatsList } from '../components/StatsList';
import { useRunHistory, useRunStatistics } from '../hooks';
import { groupRunsByMonth, shiftPeriod, type StatsPeriod } from '../stats';
import { RunError } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * E9 Lịch sử + E10 Thống kê (E9-History.dc.html), 2 tab trong cùng màn; tham số tab=stats mở thẳng Thống kê.
 * - Lịch sử: GET /runs cuộn vô hạn, nhóm theo tháng (giờ VN) + tổng km tháng; bỏ buổi đã hủy; rỗng → "Chạy ngay".
 * - Thống kê: GET /runs/statistics?period&date; mũi tên đổi kỳ (không sang tương lai, ALL không có mũi tên);
 *   7013 → về WEEK.
 */
type Tab = 'history' | 'stats';

export function RunHistoryScreen() {
  const styles = useStyles();
  const { t } = useTranslation();
  const params = useLocalSearchParams<{ tab?: string }>();
  const [tab, setTab] = useState<Tab>(params.tab === 'stats' ? 'stats' : 'history');
  return (
    <Screen header={<Header title={t('run.history.title')} />} padded={false} edges={['top', 'bottom']}>
      <View style={styles.tabs} accessibilityRole="tablist">
        {(['history', 'stats'] as const).map((key) => (
          <Pressable
            key={key}
            accessibilityRole="tab"
            accessibilityState={{ selected: tab === key }}
            onPress={() => setTab(key)}
            style={[styles.tab, tab === key && styles.tabActive]}
            testID={`history-tab-${key}`}
          >
            <Text style={[styles.tabText, tab === key && styles.tabTextActive]}>{t(`run.history.tab.${key}`)}</Text>
          </Pressable>
        ))}
      </View>
      {tab === 'history' ? <HistoryTab /> : <StatsTab />}
    </Screen>
  );
}

function HistoryTab() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const history = useRunHistory();
  const runs = useMemo(() => (history.data?.pages ?? []).flatMap((p) => p.items ?? []), [history.data]);
  const sections = useMemo(() => groupRunsByMonth(runs).map((g) => ({ ...g, title: g.key })), [runs]);

  if (history.isPending) {
    return <ActivityIndicator style={styles.loading} color={colors.primary} />;
  }
  if (history.isError && runs.length === 0) {
    return (
      <ErrorState
        title={t('run.history.loadError')}
        message={getErrorMessage(history.error)}
        actionLabel={t('common.retry')}
        onAction={() => void history.refetch()}
      />
    );
  }
  if (sections.length === 0) {
    return (
      <View style={styles.empty} testID="history-empty">
        <Text variant="title" align="center">
          {t('run.history.empty')}
        </Text>
        <Button title={t('home.runNow')} onPress={() => router.push('/run/goal')} testID="history-run-now" />
      </View>
    );
  }
  return (
    <SectionList
      sections={sections}
      keyExtractor={(r) => r.id ?? ''}
      renderSectionHeader={({ section }) => (
        <MonthHeader month={section.month} year={section.year} totalMeters={section.totalMeters} />
      )}
      renderItem={({ item }) => (
        <HistoryRow run={item} onPress={(id) => router.push({ pathname: '/run/[runId]', params: { runId: id } })} />
      )}
      stickySectionHeadersEnabled
      onEndReachedThreshold={0.4}
      onEndReached={() => {
        if (history.hasNextPage && !history.isFetchingNextPage) {
          void history.fetchNextPage();
        }
      }}
      refreshControl={<RefreshControl refreshing={history.isRefetching} onRefresh={() => void history.refetch()} />}
      ListFooterComponent={
        history.isFetchingNextPage ? <ActivityIndicator style={styles.more} color={colors.muted} /> : undefined
      }
      contentContainerStyle={styles.list}
      testID="history-list"
    />
  );
}

function StatsTab() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const [today] = useState(() => vnDateString(Date.now()));
  const [period, setPeriod] = useState<StatsPeriod>('WEEK');
  const [date, setDate] = useState(today);
  const stats = useRunStatistics(period, date);

  // 7013 (kỳ không hợp lệ) → về WEEK hôm nay
  if (stats.isError && isApiError(stats.error) && stats.error.code === RunError.INVALID_PERIOD && period !== 'WEEK') {
    setPeriod('WEEK');
    setDate(today);
  }

  const prev = shiftPeriod(period, date, -1, today);
  const next = shiftPeriod(period, date, 1, today);
  return (
    <ScrollView contentContainerStyle={styles.statsContent} testID="stats-tab">
      <PeriodSwitcher
        period={period}
        date={date}
        canPrev={prev !== null}
        canNext={next !== null}
        onPeriod={(p) => {
          setPeriod(p);
          setDate(today);
        }}
        onPrev={() => prev && setDate(prev)}
        onNext={() => next && setDate(next)}
      />
      {stats.isPending ? (
        <ActivityIndicator style={styles.loading} color={colors.primary} />
      ) : stats.data ? (
        <>
          <StatsList stats={stats.data} testID="stats-kpis" />
          <DailyDistanceChart period={period} stats={stats.data} />
        </>
      ) : (
        <ErrorState
          title={t('run.stats.loadError')}
          message={getErrorMessage(stats.error)}
          actionLabel={t('common.retry')}
          onAction={() => void stats.refetch()}
        />
      )}
    </ScrollView>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    tabs: {
      flexDirection: 'row',
      marginHorizontal: spacing.screen,
      marginBottom: spacing.sm,
      borderBottomWidth: sizes.border,
      borderBottomColor: colors.line,
    },
    tab: {
      flex: 1,
      height: sizes.touch,
      alignItems: 'center',
      justifyContent: 'center',
      borderBottomWidth: 2,
      borderBottomColor: 'transparent',
    },
    tabActive: { borderBottomColor: colors.ink },
    tabText: { fontFamily: fonts.medium, fontSize: fontSizes.md, color: colors.muted },
    tabTextActive: { fontFamily: fonts.semibold, color: colors.ink },
    loading: { marginTop: spacing.xxxl },
    more: { margin: spacing.lg },
    list: { paddingBottom: spacing.xxxl },
    empty: { flex: 1, justifyContent: 'center', gap: spacing.lg, padding: spacing.xxl },
    statsContent: { paddingBottom: spacing.xxxl, gap: spacing.sm },
  });
}
