import { useRef, useState } from 'react';
import { ActivityIndicator, FlatList, Pressable, StyleSheet, TextInput, useWindowDimensions, View } from 'react-native';
import { router } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useQueryClient } from '@tanstack/react-query';
import { Avatar, Chip, ErrorState, Icon, Pagination, Text, toast } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { useDebouncedValue } from '@/hooks/useDebouncedValue';
import { usePageState } from '@/hooks/usePageState';
import { getErrorMessage } from '@/lib/errors';
import { clubApi } from '../api';
import { ClubFilterSheet, ClubJoinButton, InvitationRow } from '../components/ClubParts';
import { clubKeys, useClubMutation, useClubPage, useReceivedInvitations } from '../hooks';
import { useClubUiStore } from '../store';
import type { ClubFilter, ClubSummary } from '../types';

/**
 * Câu lạc bộ (tab CLB): "Tạo câu lạc bộ của riêng bạn" → tạo CLB (gửi admin duyệt); lời mời đang chờ (kể cả mời làm
 * cộng tác viên); "Tất cả câu lạc bộ" dạng lưới 2 cột với ô tìm + bộ lọc, lọc nhanh Tất cả / Đã tham gia / Chưa tham gia.
 * Gồm cả CLB công khai và riêng tư; thẻ CLB: avatar + nhãn Công khai / Riêng tư, môn "Chạy bộ", tên, số thành viên,
 * nút Tham gia / Đã tham gia ✓. Mỗi lần chỉ tải 1 trang 20 CLB; thanh chuyển trang ở cuối danh sách.
 */
// mine: GET /clubs/me?keyword; notJoined: GET /clubs/search?joined=false (server lọc)
type Scope = 'all' | 'mine' | 'notJoined';

export function ClubsScreen() {
  const { t } = useTranslation();
  const styles = useStyles();
  const { colors } = useTheme();
  const client = useQueryClient();
  const { filter, setFilter } = useClubUiStore();
  const [scope, setScope] = useState<Scope>('all');
  const [text, setText] = useState('');
  const [filterOpen, setFilterOpen] = useState(false);
  const keyword = useDebouncedValue(text.trim(), 400);
  const hasFilter = !!(filter.minMembers || filter.maxMembers || filter.visibility);
  // Mỗi phạm vi là một truy vấn phân trang ở server: mỗi lần đúng 1 trang, không tải hết rồi lọc trên máy
  const searchKeyword = keyword.length >= 2 ? keyword : '';
  // Trang gắn với (phạm vi, từ khóa, bộ lọc): đổi một trong ba → tự về trang 1
  const { page, setPage, clamp } = usePageState(JSON.stringify([scope, searchKeyword, filter]));
  const listRef = useRef<FlatList<ClubSummary>>(null);
  const query = useClubPage(scope, searchKeyword, filter, page);
  const totalPages = query.data?.totalPages ?? 0;
  // Vừa rời CLB duy nhất của trang cuối → lùi về trang cuối còn lại
  clamp(totalPages, query.isSuccess && !query.isPlaceholderData);
  const goToPage = (next: number) => {
    setPage(next);
    listRef.current?.scrollToOffset({ offset: 0, animated: true });
  };
  const invitations = useReceivedInvitations(true);
  const join = useClubMutation(({ id, message }: { id: string; message?: string }) => clubApi.join(id, message));
  const cancelJoin = useClubMutation((id: string) => clubApi.cancelJoin(id));
  const respondInvite = useClubMutation(({ id, action }: { id: number; action: 'ACCEPT' | 'DECLINE' }) =>
    clubApi.respondInvitation(id, action),
  );
  const list: ClubSummary[] = query.data?.items ?? [];
  const pendingInvites =
    invitations.data?.pages.flatMap((page) => page.items ?? []).filter((i) => i.status === 'PENDING') ?? [];

  const header = (
    <View>
      <View style={styles.createRow}>
        <Text style={styles.createText}>{t('club.list.createPrompt')}</Text>
        <Pressable
          accessibilityRole="button"
          onPress={() => router.push('/(tabs)/clubs/create')}
          style={({ pressed }) => [styles.createBtn, pressed && styles.pressed]}
          testID="club-create-open"
        >
          <Text style={styles.createBtnText}>{t('club.list.createNow')}</Text>
        </Pressable>
      </View>
      {pendingInvites.length ? (
        <View style={styles.invites}>
          <Text style={styles.sectionTitle} testID="club-invitations-title">
            {t('club.invites.title', { count: pendingInvites.length })}
          </Text>
          {pendingInvites.map((invite) => (
            <InvitationRow
              key={invite.id}
              invitation={invite}
              onRespond={(action) =>
                respondInvite.mutate({ id: invite.id, action }, { onError: (e) => toast.error(getErrorMessage(e)) })
              }
            />
          ))}
        </View>
      ) : null}
      <View style={styles.allHead}>
        <Text style={styles.sectionTitle}>{t('club.list.allClubs')}</Text>
        <View style={styles.searchRow}>
          <View style={styles.searchBox}>
            <Icon name="search" size={sizes.iconSm} color={colors.muted} />
            <TextInput
              value={text}
              onChangeText={setText}
              placeholder={t('club.list.search')}
              placeholderTextColor={colors.muted}
              returnKeyType="search"
              style={styles.searchText}
              accessibilityLabel={t('club.list.search')}
              testID="club-search-input"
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
          <Pressable
            accessibilityRole="button"
            accessibilityLabel={t('club.filter.open')}
            onPress={() => setFilterOpen(true)}
            style={styles.filterBtn}
            testID="club-filter-open"
          >
            <Icon name="filter" size={sizes.iconSm} color={colors.ink} />
            {hasFilter ? <View style={styles.filterDot} /> : null}
          </Pressable>
        </View>
        <View style={styles.scopes}>
          <Chip
            label={t('club.list.scopeAll')}
            selected={scope === 'all'}
            onPress={() => setScope('all')}
            testID="clubs-scope-all"
          />
          <Chip
            label={t('club.list.scopeMine')}
            selected={scope === 'mine'}
            onPress={() => setScope('mine')}
            testID="clubs-scope-mine"
          />
          <Chip
            label={t('club.list.scopeNotJoined')}
            selected={scope === 'notJoined'}
            onPress={() => setScope('notJoined')}
            testID="clubs-scope-not-joined"
          />
        </View>
      </View>
    </View>
  );

  return (
    <SafeAreaView style={styles.safe} edges={['top']} testID="clubs-screen">
      <View style={styles.topBar}>
        <Text style={styles.topTitle} accessibilityRole="header">
          {t('club.title')}
        </Text>
      </View>
      {query.isError ? (
        <ErrorState
          title={t('club.loadError')}
          message={getErrorMessage(query.error)}
          actionLabel={t('common.retry')}
          onAction={() => void client.invalidateQueries({ queryKey: clubKeys.all })}
          testID="clubs-error"
        />
      ) : (
        <FlatList
          ref={listRef}
          data={list}
          keyExtractor={(item) => item.id}
          numColumns={2}
          columnWrapperStyle={styles.column}
          contentContainerStyle={styles.listContent}
          ListHeaderComponent={header}
          renderItem={({ item }) => (
            <ClubGridCard
              club={item}
              onJoin={(id, message) => join.mutateAsync({ id, message })}
              onCancelJoin={(id) => cancelJoin.mutateAsync(id)}
            />
          )}
          keyboardShouldPersistTaps="handled"
          ListEmptyComponent={
            query.isPending ? (
              <ActivityIndicator style={styles.loading} color={colors.primary} />
            ) : (
              <Text style={styles.empty}>
                {scope === 'mine'
                  ? t('club.emptyMine')
                  : scope === 'notJoined'
                    ? t('club.list.emptyNotJoined')
                    : t('club.emptySearch')}
              </Text>
            )
          }
          ListFooterComponent={
            totalPages > 0 ? (
              <View style={styles.pager}>
                <Pagination
                  page={page}
                  totalPages={totalPages}
                  onChange={goToPage}
                  disabled={query.isFetching}
                  testID="clubs-pagination"
                />
                {query.isPlaceholderData ? (
                  <ActivityIndicator size="small" color={colors.primary} />
                ) : (
                  <Text style={styles.pageInfo} testID="clubs-page-info">
                    {t('club.list.pageInfo', {
                      page: page + 1,
                      total: totalPages,
                      count: query.data?.totalElements ?? 0,
                    })}
                  </Text>
                )}
              </View>
            ) : undefined
          }
          refreshing={query.isRefetching && !query.isPlaceholderData}
          onRefresh={() => {
            void query.refetch();
            void invitations.refetch();
          }}
          testID="club-list"
        />
      )}
      <ClubFilterSheet
        key={filterOpen ? 'filter-open' : 'filter-closed'}
        visible={filterOpen}
        value={filter}
        onClose={() => setFilterOpen(false)}
        onApply={(next: Partial<ClubFilter>) => {
          setFilter(next);
          setFilterOpen(false);
          void client.invalidateQueries({ queryKey: clubKeys.all });
        }}
      />
    </SafeAreaView>
  );
}

function ClubGridCard({
  club,
  onJoin,
  onCancelJoin,
}: {
  club: ClubSummary;
  onJoin: (id: string, message?: string) => Promise<unknown>;
  onCancelJoin: (id: string) => Promise<unknown>;
}) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const open = () => router.push({ pathname: '/(tabs)/clubs/[clubId]', params: { clubId: club.id } });
  // Nửa hàng cố định (không flex) để thẻ lẻ cuối trang không kéo rộng hết hàng
  const { width } = useWindowDimensions();
  const cardWidth = (width - spacing.screen * 2 - spacing.md) / 2;
  return (
    <Pressable
      accessibilityRole="button"
      onPress={open}
      style={({ pressed }) => [styles.card, { width: cardWidth }, pressed && styles.pressed]}
      testID={`club-card-${club.id}`}
    >
      <View style={styles.cardTop}>
        <Avatar uri={club.avatarUrl} name={club.name} size={60} variant="initials" />
        <VisibilityBadge isPrivate={club.visibility === 'PRIVATE'} />
      </View>
      <View style={styles.sportRow}>
        <Icon name="run" size={16} color={colors.primary} />
        <Text style={styles.sport} numberOfLines={1}>
          {t('club.list.sport')}
        </Text>
      </View>
      <Text style={styles.cardName} numberOfLines={2}>
        {club.name}
      </Text>
      <Text style={styles.members}>{t('club.memberCount', { count: club.memberCount ?? 0 })}</Text>
      <ClubJoinButton club={club} onJoin={onJoin} onCancelJoin={onCancelJoin} onOpenClub={open} block />
    </Pressable>
  );
}

/** Nhãn loại CLB trên thẻ: Công khai (xanh) / Riêng tư (xám, ổ khóa). */
function VisibilityBadge({ isPrivate }: { isPrivate: boolean }) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const color = isPrivate ? colors.ink2 : colors.primary;
  return (
    <View
      style={[styles.badge, isPrivate ? styles.badgePrivate : styles.badgePublic]}
      testID={isPrivate ? 'club-badge-private' : 'club-badge-public'}
    >
      <Icon name={isPrivate ? 'lock' : 'globe'} size={12} color={color} />
      <Text style={[styles.badgeText, { color }]} numberOfLines={1}>
        {t(isPrivate ? 'club.private' : 'club.public')}
      </Text>
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    safe: { flex: 1, backgroundColor: colors.chip },
    pressed: { opacity: 0.85 },
    topBar: {
      height: sizes.header,
      alignItems: 'center',
      justifyContent: 'center',
      backgroundColor: colors.paper,
      borderBottomWidth: sizes.border,
      borderBottomColor: colors.line,
    },
    topTitle: { fontFamily: fonts.bold, fontSize: fontSizes.xl, color: colors.ink },
    createRow: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      paddingHorizontal: spacing.screen,
      paddingVertical: spacing.lg,
      backgroundColor: colors.paper,
      marginHorizontal: -spacing.screen,
    },
    createText: { flex: 1, fontFamily: fonts.medium, fontSize: fontSizes.md, color: colors.ink },
    createBtn: {
      paddingHorizontal: spacing.lg,
      height: 40,
      borderRadius: radius.input,
      backgroundColor: colors.primarySoft,
      alignItems: 'center',
      justifyContent: 'center',
    },
    createBtnText: { fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.primary },
    invites: { gap: spacing.sm, paddingTop: spacing.lg },
    allHead: { gap: spacing.md, paddingTop: spacing.lg, paddingBottom: spacing.md },
    sectionTitle: { fontFamily: fonts.bold, fontSize: fontSizes.xl, color: colors.ink },
    searchRow: { flexDirection: 'row', gap: spacing.sm },
    searchBox: {
      flex: 1,
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      height: 46,
      paddingHorizontal: spacing.md,
      borderRadius: radius.input,
      backgroundColor: colors.surface,
    },
    searchText: { flex: 1, fontFamily: fonts.regular, fontSize: fontSizes.md, color: colors.ink, paddingVertical: 0 },
    filterBtn: {
      width: 46,
      height: 46,
      borderRadius: radius.input,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
      alignItems: 'center',
      justifyContent: 'center',
    },
    filterDot: {
      position: 'absolute',
      top: 8,
      right: 8,
      width: 8,
      height: 8,
      borderRadius: 4,
      backgroundColor: colors.primary,
    },
    scopes: { flexDirection: 'row', gap: spacing.sm },
    listContent: { paddingHorizontal: spacing.screen, paddingBottom: spacing.xxxl },
    column: { gap: spacing.md, marginBottom: spacing.md },
    card: {
      gap: spacing.sm,
      padding: spacing.md,
      borderRadius: radius.cardLg,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
    },
    cardTop: { flexDirection: 'row', alignItems: 'flex-start', justifyContent: 'space-between', gap: spacing.xs },
    badge: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: 3,
      flexShrink: 1,
      paddingHorizontal: spacing.sm,
      paddingVertical: 3,
      borderRadius: radius.pill,
    },
    badgePublic: { backgroundColor: colors.primarySoft },
    badgePrivate: { backgroundColor: colors.chip },
    badgeText: { fontFamily: fonts.semibold, fontSize: fontSizes.xs },
    pager: { alignItems: 'center', paddingTop: spacing.sm },
    pageInfo: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    sportRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.xs, marginTop: spacing.xs },
    sport: { flexShrink: 1, fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.ink2 },
    cardName: {
      fontFamily: fonts.bold,
      fontSize: fontSizes.md,
      lineHeight: fontSizes.md * 1.35,
      color: colors.ink,
      minHeight: fontSizes.md * 2.7,
    },
    members: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    loading: { marginTop: spacing.xxl },
    empty: {
      fontFamily: fonts.regular,
      fontSize: fontSizes.md,
      color: colors.muted,
      textAlign: 'center',
      marginTop: spacing.xxl,
    },
  });
}
