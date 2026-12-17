import { useCallback, useMemo, useState } from 'react';
import { RefreshControl, ScrollView, StyleSheet, View } from 'react-native';
import { router, useFocusEffect } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { SafeAreaView } from 'react-native-safe-area-context';
import { spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { useChatUnreadCount, useUnreadCount } from '@/features/notifications';
import { useMyProfile } from '@/features/profile';
import { useCurrentRun, useRunStatistics } from '@/features/run';
import { useUserSuggestions } from '@/features/social';
import { getErrorMessage } from '@/lib/errors';
import { vnDateString } from '@/utils/vnTime';
import { EventsCarousel } from '../components/EventsCarousel';
import {
  ActiveRunBar,
  BlockError,
  GreetingHeader,
  LastRunCard,
  SectionTitle,
  StatsCard,
} from '../components/HomeParts';
import { SuggestionsRow, type SuggestedUser } from '../components/SuggestionsRow';
import { useEventHighlights, useHomeSummary } from '../hooks';

/**
 * Trang chủ, từ trên xuống: lời chào theo buổi (giờ VN) + tìm kiếm / tin nhắn / thông báo; thống kê chung
 * (GET /runs/statistics?period=ALL: tổng km, tổng thời gian, số buổi; chưa có → 0); lần chạy gần nhất (GET /runs/home
 * lastRun: bản đồ + km + thời gian; không có thì ẩn khối); sự kiện nổi bật (GET /clubs/events/highlights; "Xem tất
 * cả" → /events có bộ lọc); gợi ý kết bạn (GET /social/users/suggestions; "Xem tất cả" và nút tìm → /social/athletes).
 * Mỗi khối tải / lỗi độc lập; kéo xuống làm mới tất cả. Mỗi lần tab được focus: làm mới /runs/current và badge.
 */
const SUGGESTION_COUNT = 10;

export function HomeScreen() {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const [today] = useState(() => vnDateString(Date.now()));
  const profile = useMyProfile();
  const current = useCurrentRun();
  const stats = useRunStatistics('ALL', today);
  const summary = useHomeSummary();
  const highlights = useEventHighlights();
  const suggestions = useUserSuggestions(SUGGESTION_COUNT);
  const unread = useUnreadCount();
  const chatUnread = useChatUnreadCount();

  const refetchCurrent = current.refetch;
  const refetchUnread = unread.refetch;
  const refetchChat = chatUnread.refetch;
  useFocusEffect(
    useCallback(() => {
      void refetchCurrent();
      void refetchUnread();
      void refetchChat();
    }, [refetchCurrent, refetchUnread, refetchChat]),
  );

  const refreshing =
    stats.isRefetching ||
    summary.isRefetching ||
    highlights.isRefetching ||
    profile.isRefetching ||
    suggestions.isRefetching;
  const refreshAll = () => {
    void Promise.all([
      profile.refetch(),
      current.refetch(),
      stats.refetch(),
      summary.refetch(),
      highlights.refetch(),
      suggestions.refetch(),
      unread.refetch(),
      chatUnread.refetch(),
    ]);
  };

  const events = highlights.data ?? [];
  const lastRun = summary.data?.lastRun;
  const suggestedUsers = useMemo<SuggestedUser[]>(
    () =>
      (suggestions.data?.pages[0]?.items ?? []).flatMap((i) =>
        i.user?.userId ? [{ userId: i.user.userId, displayName: i.user.displayName, avatarUrl: i.user.avatarUrl }] : [],
      ),
    [suggestions.data],
  );
  const openAthletes = () => router.push('/social/athletes');

  return (
    <SafeAreaView style={styles.safe} edges={['top']}>
      <ScrollView
        contentContainerStyle={styles.content}
        refreshControl={<RefreshControl refreshing={refreshing} onRefresh={refreshAll} />}
        testID="home"
      >
        <GreetingHeader
          name={profile.data?.displayName}
          avatarUrl={profile.data?.avatarUrl}
          chatUnread={chatUnread.data ?? 0}
          notificationUnread={unread.data ?? 0}
          onAvatar={() => router.navigate('/(tabs)/profile')}
          onSearch={openAthletes}
          onChat={() => router.push('/social/chat')}
          onNotifications={() => router.push('/notifications')}
        />

        {current.data ? <ActiveRunBar onPress={() => router.push('/run/live')} /> : null}

        {stats.isError ? (
          <BlockError
            message={getErrorMessage(stats.error)}
            onRetry={() => void stats.refetch()}
            testID="home-stats-error"
          />
        ) : (
          <StatsCard
            distanceMeters={stats.data?.distanceMeters ?? 0}
            durationSeconds={stats.data?.activeDurationSeconds ?? 0}
            runCount={stats.data?.runCount ?? 0}
          />
        )}

        {summary.isError ? (
          <BlockError
            message={getErrorMessage(summary.error)}
            onRetry={() => void summary.refetch()}
            testID="home-summary-error"
          />
        ) : lastRun ? (
          <View style={styles.section} testID="home-last-run-section">
            <SectionTitle
              title={t('home.lastRun')}
              action={t('home.history')}
              onAction={() => router.push('/run/history')}
              testID="home-history"
            />
            <LastRunCard
              run={lastRun}
              onPress={(id) => router.push({ pathname: '/run/[runId]', params: { runId: id } })}
            />
          </View>
        ) : null}

        {highlights.isError ? (
          <BlockError
            message={getErrorMessage(highlights.error)}
            onRetry={() => void highlights.refetch()}
            testID="home-events-error"
          />
        ) : events.length > 0 ? (
          <View style={styles.section} testID="home-events-section">
            <SectionTitle
              title={t('home.events')}
              action={t('home.seeAll')}
              onAction={() => router.push('/events')}
              testID="home-events-all"
            />
            <EventsCarousel
              events={events}
              onOpen={(eventId, clubId) => {
                router.push({ pathname: '/(tabs)/clubs/events/[eventId]', params: { eventId, clubId } });
              }}
            />
          </View>
        ) : null}

        {suggestedUsers.length > 0 ? (
          <View style={styles.section} testID="home-suggestions-section">
            <SectionTitle
              title={t('home.suggestions')}
              action={t('home.seeAll')}
              onAction={openAthletes}
              testID="home-suggestions-all"
            />
            <SuggestionsRow users={suggestedUsers} />
          </View>
        ) : null}
      </ScrollView>
    </SafeAreaView>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    safe: { flex: 1, backgroundColor: colors.paper },
    content: { paddingTop: spacing.md + spacing.xxs, paddingBottom: spacing.xxxl, gap: spacing.xxl },
    section: { gap: spacing.md },
  });
