import { useCallback, useMemo, useState } from 'react';
import { ActivityIndicator, FlatList, Pressable, StyleSheet, TextInput, View } from 'react-native';
import { router, useFocusEffect } from 'expo-router';
import { setStatusBarStyle } from 'expo-status-bar';
import { useTranslation } from 'react-i18next';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import Svg, { Defs, LinearGradient, Rect, Stop } from 'react-native-svg';
import { Icon, Text } from '@/components/ui';
import { brandColors, fonts, fontSizes, radius, shadows, sizes, spacing } from '@/constants/theme';
import { useDebouncedValue } from '@/hooks/useDebouncedValue';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage } from '@/lib/errors';
import { EventFilterSheet } from '../components/EventFilterSheet';
import { EventListCard } from '../components/EventVisuals';
import { useEventBrowse } from '../hooks';
import { EMPTY_EVENT_FILTER, type EventBrowseFilter } from '../types';

/**
 * "Xem tất cả" sự kiện (từ Trang chủ): ô tìm theo tên + nút Bộ lọc (EventFilterSheet). GET /clubs/events cuộn vô hạn,
 * đang diễn ra trước, rồi sắp diễn ra, rồi đã kết thúc. Bấm thẻ → chi tiết sự kiện.
 */
export function EventsBrowseScreen() {
  const styles = useStyles();
  const { colors, isDark } = useTheme();
  const { t } = useTranslation();
  const insets = useSafeAreaInsets();
  const [text, setText] = useState('');
  const [filter, setFilter] = useState<EventBrowseFilter>(EMPTY_EVENT_FILTER);
  const [filterOpen, setFilterOpen] = useState(false);
  // Đổi key mỗi lần mở: sheet dựng lại, bản nháp bắt đầu từ bộ lọc đang áp dụng
  const [filterKey, setFilterKey] = useState(0);
  const keyword = useDebouncedValue(text.trim(), 400);
  const query = useEventBrowse(keyword, filter);
  const events = useMemo(() => (query.data?.pages ?? []).flatMap((p) => p.items ?? []), [query.data]);
  const filtered = filter.joined !== null || filter.phase !== null || !!filter.from || !!filter.to;

  // Chữ thanh trạng thái trắng trên dải lam phía trên, rời màn thì trả lại
  useFocusEffect(
    useCallback(() => {
      setStatusBarStyle('light');
      return () => setStatusBarStyle(isDark ? 'light' : 'dark');
    }, [isDark]),
  );

  return (
    <View style={styles.root}>
      <View style={[styles.top, { height: insets.top + radius.sheet + spacing.sm }]}>
        <Svg width="100%" height="100%">
          <Defs>
            <LinearGradient id="events-top" x1="0" y1="0" x2="1" y2="0">
              <Stop offset="0" stopColor={brandColors.heroTop} />
              <Stop offset="1" stopColor={brandColors.heroBottom} />
            </LinearGradient>
          </Defs>
          <Rect x={0} y={0} width="100%" height="100%" fill="url(#events-top)" />
        </Svg>
      </View>
      <View style={[styles.panel, { marginTop: insets.top + spacing.sm }]}>
        <View style={styles.bar}>
          <Pressable
            accessibilityRole="button"
            accessibilityLabel={t('common.back')}
            onPress={() => router.back()}
            style={styles.back}
            testID="events-back"
          >
            <Icon name="back" />
          </Pressable>
          <View style={styles.searchPill}>
            <Icon name="search" size={sizes.icon} color={colors.muted} />
            <TextInput
              value={text}
              onChangeText={setText}
              placeholder={t('club.browse.searchPlaceholder')}
              placeholderTextColor={colors.muted}
              returnKeyType="search"
              style={styles.input}
              accessibilityLabel={t('club.browse.searchPlaceholder')}
              testID="events-search"
            />
            <Pressable
              accessibilityRole="button"
              accessibilityLabel={t('club.browse.filter')}
              onPress={() => {
                setFilterKey((k) => k + 1);
                setFilterOpen(true);
              }}
              style={styles.filterBtn}
              testID="events-filter"
            >
              <Icon name="filter" size={sizes.icon} color={colors.white} />
              {filtered ? <View style={styles.filterDot} testID="events-filter-active" /> : null}
            </Pressable>
          </View>
        </View>
        {query.isPending ? (
          <ActivityIndicator style={styles.hint} color={colors.primary} />
        ) : (
          <FlatList
            data={events}
            keyExtractor={(e) => e.id}
            renderItem={({ item }) => (
              <EventListCard
                event={item}
                onPress={() =>
                  router.push({
                    pathname: '/(tabs)/clubs/events/[eventId]',
                    params: { eventId: item.id, clubId: item.clubId },
                  })
                }
              />
            )}
            contentContainerStyle={[styles.list, { paddingBottom: insets.bottom + spacing.xxl }]}
            onRefresh={() => void query.refetch()}
            refreshing={query.isRefetching && !query.isFetchingNextPage}
            onEndReachedThreshold={0.4}
            onEndReached={() => {
              if (query.hasNextPage && !query.isFetchingNextPage) {
                void query.fetchNextPage();
              }
            }}
            ListFooterComponent={query.isFetchingNextPage ? <ActivityIndicator color={colors.primary} /> : undefined}
            ListEmptyComponent={
              <Text variant="bodySm" color={colors.muted} align="center" style={styles.hint} testID="events-empty">
                {query.isError ? getErrorMessage(query.error) : t('club.browse.empty')}
              </Text>
            }
            keyboardShouldPersistTaps="handled"
            testID="events-list"
          />
        )}
      </View>
      <EventFilterSheet
        key={filterKey}
        visible={filterOpen}
        value={filter}
        onApply={(next) => {
          setFilter(next);
          setFilterOpen(false);
        }}
        onClose={() => setFilterOpen(false)}
      />
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    root: { flex: 1, backgroundColor: colors.paper },
    top: { position: 'absolute', top: 0, left: 0, right: 0 },
    panel: {
      flex: 1,
      backgroundColor: colors.paper,
      borderTopLeftRadius: radius.sheet,
      borderTopRightRadius: radius.sheet,
      overflow: 'hidden',
    },
    bar: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.xs,
      paddingLeft: spacing.sm,
      paddingRight: spacing.screen,
      paddingTop: spacing.lg,
      paddingBottom: spacing.lg,
      backgroundColor: colors.paper,
      ...shadows.card,
    },
    back: { width: sizes.touch, height: sizes.touch, alignItems: 'center', justifyContent: 'center' },
    searchPill: {
      flex: 1,
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      height: sizes.input + spacing.sm,
      paddingLeft: spacing.lg,
      paddingRight: spacing.xs,
      borderRadius: radius.pill,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
    },
    input: { flex: 1, fontFamily: fonts.regular, fontSize: fontSizes.lg, color: colors.ink, paddingVertical: 0 },
    filterBtn: {
      width: sizes.input,
      height: sizes.input,
      borderRadius: radius.pill,
      backgroundColor: colors.primary,
      alignItems: 'center',
      justifyContent: 'center',
    },
    filterDot: {
      position: 'absolute',
      top: spacing.sm,
      right: spacing.sm,
      width: sizes.dot,
      height: sizes.dot,
      borderRadius: radius.pill,
      backgroundColor: colors.gold,
      borderWidth: sizes.borderStrong,
      borderColor: colors.white,
    },
    list: { gap: spacing.md, paddingHorizontal: spacing.screen, paddingTop: spacing.lg },
    hint: { marginTop: spacing.xxl, paddingHorizontal: spacing.xl },
  });
}
