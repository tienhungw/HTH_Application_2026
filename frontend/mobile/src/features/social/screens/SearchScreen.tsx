import { useEffect, useMemo, useState } from 'react';
import { ActivityIndicator, FlatList, Pressable, StyleSheet, TextInput, View } from 'react-native';
import { router } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { SafeAreaView } from 'react-native-safe-area-context';
import { Chip, Icon, Text } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useDebouncedValue } from '@/hooks/useDebouncedValue';
import { getErrorMessage } from '@/lib/errors';
import { storage } from '@/lib/storage';
import { UserSearchRow } from '../components/Rows';
import { SEARCH_MIN_LENGTH, useUserSearch } from '../hooks';
import { SOCIAL_LIMITS } from '../types';
import { ClubCard, EventCard, clubApi, useClubMutation, useClubSearch, useHighlights } from '@/features/club';
import type { ClubSummary } from '@/features/club';
import { useTheme } from '@/hooks/useTheme';

/**
 * C2 Tìm kiếm (C2-Search.dc.html): tìm Người dùng, CLB và các sự kiện nổi bật.
 * Ô tìm tự focus; gõ xong 400 ms mới gọi; dưới 2 ký tự không gọi; React Query hủy request cũ khi từ khóa đổi.
 * GET /social/users/search cuộn vô hạn; mỗi dòng có RelationshipButton. 10 từ khóa gần nhất hiện khi ô trống.
 */
type Tab = 'users' | 'clubs' | 'events';

export function SearchScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const [text, setText] = useState('');
  const [tab, setTab] = useState<Tab>('users');
  const [recent, setRecent] = useState<string[]>([]);
  const keyword = useDebouncedValue(text.trim(), 400);
  const search = useUserSearch(tab === 'users' ? keyword : '');
  const items = useMemo(() => (search.data?.pages ?? []).flatMap((p) => p.items ?? []), [search.data]);
  const clubs = useClubSearch(
    keyword.length >= SEARCH_MIN_LENGTH ? keyword : '',
    {},
    tab === 'clubs' && keyword.length >= SEARCH_MIN_LENGTH,
  );
  const highlights = useHighlights(tab === 'events' && keyword.length >= SEARCH_MIN_LENGTH);
  // TODO(api): highlights has no keyword filter and there is no system-wide event search endpoint yet.
  // Keep the UI filter local until club-service exposes search semantics for all visible events.
  const joinClub = useClubMutation(({ id, message }: { id: string; message?: string }) => clubApi.join(id, message));
  const cancelClubJoin = useClubMutation((id: string) => clubApi.cancelJoin(id));
  const clubRows = useMemo(() => clubs.data?.pages.flatMap((p) => p.items ?? []) ?? [], [clubs.data]);
  const eventRows = useMemo(
    () =>
      (highlights.data ?? []).filter((event) => {
        const q = keyword.toLocaleLowerCase('vi');
        return `${event.name} ${event.clubName} ${event.description}`.toLocaleLowerCase('vi').includes(q);
      }),
    [highlights.data, keyword],
  );

  useEffect(() => {
    void storage.getRecentSearches().then(setRecent);
  }, []);

  // Lưu từ khóa đã tìm có kết quả trả về
  const searched = tab === 'users' && search.isSuccess && keyword.length >= SEARCH_MIN_LENGTH ? keyword : null;
  useEffect(() => {
    if (searched) {
      void storage.addRecentSearch(searched, SOCIAL_LIMITS.recentKeywords).then(setRecent);
    }
  }, [searched]);

  let body;
  if (text.trim().length === 0) {
    body = (
      <View style={styles.recent} testID="search-recent">
        {recent.length > 0 ? <Text variant="overline">{t('social.search.recent')}</Text> : null}
        {recent.map((k) => (
          <Pressable
            key={k}
            accessibilityRole="button"
            onPress={() => setText(k)}
            style={styles.recentRow}
            testID={`recent-${k}`}
          >
            <Icon name="search" size={sizes.iconSm} color={colors.muted} />
            <Text variant="bodySm">{k}</Text>
          </Pressable>
        ))}
      </View>
    );
  } else if (text.trim().length < SEARCH_MIN_LENGTH) {
    body = (
      <Text variant="bodySm" color={colors.muted} align="center" style={styles.hint} testID="search-too-short">
        {t('social.search.tooShort', { min: SEARCH_MIN_LENGTH })}
      </Text>
    );
  } else if (
    keyword !== text.trim() ||
    (tab === 'users' && search.isPending) ||
    (tab === 'clubs' && clubs.isPending) ||
    (tab === 'events' && highlights.isPending)
  ) {
    body = <ActivityIndicator style={styles.hint} color={colors.primary} />;
  } else if (tab === 'users') {
    body = (
      <FlatList
        data={items}
        keyExtractor={(i) => i.user?.userId ?? ''}
        renderItem={({ item }) => (
          <UserSearchRow
            item={item}
            onPress={() =>
              item.user?.userId &&
              router.push({ pathname: '/social/friend/[userId]', params: { userId: item.user.userId } })
            }
          />
        )}
        onEndReachedThreshold={0.4}
        onEndReached={() => {
          if (search.hasNextPage && !search.isFetchingNextPage) {
            void search.fetchNextPage();
          }
        }}
        keyboardShouldPersistTaps="handled"
        ListEmptyComponent={
          <Text variant="bodySm" color={colors.muted} align="center" style={styles.hint} testID="search-empty">
            {search.isError ? getErrorMessage(search.error) : t('social.search.empty')}
          </Text>
        }
        testID="search-results"
      />
    );
  } else if (tab === 'clubs') {
    body = (
      <FlatList
        data={clubRows as ClubSummary[]}
        keyExtractor={(club) => club.id}
        renderItem={({ item }) => (
          <ClubCard
            club={item}
            onPress={() => router.push({ pathname: '/(tabs)/clubs/[clubId]', params: { clubId: item.id } })}
            onJoin={(id, message) => joinClub.mutateAsync({ id, message })}
            onCancelJoin={(id) => cancelClubJoin.mutateAsync(id)}
          />
        )}
        onEndReached={() => {
          if (clubs.hasNextPage && !clubs.isFetchingNextPage) void clubs.fetchNextPage();
        }}
        onEndReachedThreshold={0.4}
        ListEmptyComponent={
          <Text variant="bodySm" color={colors.muted} align="center" style={styles.hint}>
            {clubs.isError ? getErrorMessage(clubs.error) : t('club.emptySearch')}
          </Text>
        }
        testID="search-club-results"
      />
    );
  } else {
    body = (
      <FlatList
        data={eventRows}
        keyExtractor={(event) => event.id}
        renderItem={({ item }) => (
          <EventCard
            event={item}
            onPress={() =>
              router.push({
                pathname: '/(tabs)/clubs/events/[eventId]',
                params: { eventId: item.id, clubId: item.clubId },
              })
            }
          />
        )}
        ListEmptyComponent={
          <Text variant="bodySm" color={colors.muted} align="center" style={styles.hint}>
            {highlights.isError ? getErrorMessage(highlights.error) : t('club.event.searchEmpty')}
          </Text>
        }
        testID="search-event-results"
      />
    );
  }

  return (
    <SafeAreaView style={styles.safe} edges={['top', 'bottom']}>
      <View style={styles.bar}>
        <Pressable
          accessibilityRole="button"
          accessibilityLabel={t('common.back')}
          onPress={() => router.back()}
          style={styles.iconBtn}
          testID="search-back"
        >
          <Icon name="back" />
        </Pressable>
        <View style={styles.inputBox}>
          <Icon name="search" size={sizes.iconSm} color={colors.muted} />
          <TextInput
            value={text}
            onChangeText={setText}
            autoFocus
            placeholder={t('social.search.placeholder')}
            placeholderTextColor={colors.offline}
            returnKeyType="search"
            style={styles.input}
            accessibilityLabel={t('social.search.placeholder')}
            testID="search-input"
          />
          {text ? (
            <Pressable
              accessibilityRole="button"
              accessibilityLabel={t('social.search.clear')}
              onPress={() => setText('')}
              hitSlop={8}
            >
              <Icon name="close" size={sizes.iconSm} color={colors.muted} />
            </Pressable>
          ) : null}
        </View>
      </View>
      <View style={styles.tabs}>
        {(['users', 'clubs', 'events'] as const).map((key) => (
          <Chip
            key={key}
            label={t(`social.search.tab.${key}`)}
            selected={tab === key}
            onPress={() => setTab(key)}
            testID={`search-tab-${key}`}
          />
        ))}
      </View>
      {body}
    </SafeAreaView>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    safe: { flex: 1, backgroundColor: colors.paper },
    bar: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.xs,
      paddingHorizontal: spacing.sm,
      paddingVertical: spacing.sm,
    },
    iconBtn: { width: sizes.touch, height: sizes.touch, alignItems: 'center', justifyContent: 'center' },
    inputBox: {
      flex: 1,
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      height: sizes.input - 4,
      paddingHorizontal: spacing.md,
      borderRadius: radius.input,
      borderWidth: sizes.border,
      borderColor: colors.inputBorder,
      backgroundColor: colors.surface,
    },
    input: { flex: 1, fontFamily: fonts.regular, fontSize: fontSizes.lg, color: colors.ink, paddingVertical: 0 },
    tabs: { flexDirection: 'row', gap: spacing.sm, paddingHorizontal: spacing.screen, paddingBottom: spacing.sm },
    hint: { marginTop: spacing.xxl, paddingHorizontal: spacing.xl },
    recent: { paddingHorizontal: spacing.screen, gap: spacing.xs },
    recentRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, minHeight: sizes.touch },
  });
}
