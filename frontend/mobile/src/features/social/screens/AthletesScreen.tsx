import { useRef, useState } from 'react';
import { ActivityIndicator, FlatList, Pressable, StyleSheet, TextInput, View } from 'react-native';
import { router } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { SafeAreaView } from 'react-native-safe-area-context';
import { Avatar, Chip, Icon, Pagination, Text, toast } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useDebouncedValue } from '@/hooks/useDebouncedValue';
import { usePageState } from '@/hooks/usePageState';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage } from '@/lib/errors';
import {
  PAGE_SIZE,
  SEARCH_MIN_LENGTH,
  useAthletePage,
  useRelationAction,
  type AthleteFilter,
  type RelationAction,
} from '../hooks';
import type { RelationshipStatus, UserSearchItem } from '../types';

/**
 * Danh sách vận động viên (mở từ nút Tìm kiếm và "Xem tất cả" của Gợi ý cho bạn ở Trang chủ).
 * Ô trống: gợi ý kết bạn GET /social/users/suggestions; gõ từ 2 ký tự: GET /social/users/search.
 * Mỗi lần tải đúng 1 trang 20 người; thanh chuyển trang ở cuối danh sách (đổi bộ lọc / từ khóa → về trang 1).
 * Nút bên phải theo quan hệ: Kết bạn (gửi lời mời), Đã gửi (bấm để hủy), Chấp nhận, Bạn bè (mở hồ sơ).
 * Lọc dưới ô tìm kiếm:
 * - Tất cả: ô trống → bạn bè (GET /social/friends) rồi gợi ý; có từ khóa → kết quả tìm kiếm.
 * - Chưa là bạn bè: ô trống → gợi ý; có từ khóa → kết quả tìm kiếm trừ bạn bè.
 * - Bạn bè: GET /social/friends?keyword=… (lọc theo tên khi có từ khóa).
 */
type Filter = AthleteFilter;
const FILTERS: Filter[] = ['all', 'others', 'friends'];
export function AthletesScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const [text, setText] = useState('');
  const keyword = useDebouncedValue(text.trim(), 400);
  const searching = keyword.length >= SEARCH_MIN_LENGTH;
  const [filter, setFilter] = useState<Filter>('all');
  // Trang gắn với (bộ lọc, từ khóa): đổi một trong hai → tự về trang 1
  const { page, setPage, clamp } = usePageState(JSON.stringify([filter, searching ? keyword : '']));
  const result = useAthletePage(filter, searching ? keyword : '', page);
  const { items, totalPages } = result;
  // Trang cuối bị trống (vd. dữ liệu đổi) → lùi về trang cuối còn lại
  clamp(totalPages, !result.isPending && !result.error && !result.isPlaceholderData);
  const listRef = useRef<FlatList<UserSearchItem>>(null);
  const goToPage = (next: number) => {
    setPage(next);
    listRef.current?.scrollToOffset({ offset: 0, animated: true });
  };
  const typing = text.trim() !== keyword;

  return (
    <SafeAreaView style={styles.safe} edges={['top', 'bottom']}>
      <View style={styles.header}>
        <Pressable
          accessibilityRole="button"
          accessibilityLabel={t('common.back')}
          onPress={() => router.back()}
          style={styles.back}
          testID="athletes-back"
        >
          <Icon name="back" />
        </Pressable>
        <Text style={styles.title} accessibilityRole="header" numberOfLines={1}>
          {t('social.athletes.title')}
        </Text>
        <View style={styles.back} />
      </View>
      <View style={styles.searchRow}>
        <View style={styles.searchBox}>
          <Icon name="search" size={sizes.iconSm} color={colors.muted} />
          <TextInput
            value={text}
            onChangeText={setText}
            placeholder={t('social.athletes.placeholder')}
            placeholderTextColor={colors.muted}
            returnKeyType="search"
            style={styles.input}
            accessibilityLabel={t('social.athletes.placeholder')}
            testID="athletes-input"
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
      <View style={styles.filters}>
        {FILTERS.map((f) => (
          <Chip
            key={f}
            label={t(`social.athletes.filter.${f}`)}
            selected={filter === f}
            onPress={() => setFilter(f)}
            testID={`athletes-filter-${f}`}
          />
        ))}
      </View>
      {typing || result.isPending ? (
        <ActivityIndicator style={styles.hint} color={colors.primary} />
      ) : (
        <FlatList
          ref={listRef}
          data={items}
          // Mỗi trang cố định 20 người: dựng đủ cả trang
          initialNumToRender={PAGE_SIZE}
          keyExtractor={(i) => i.user?.userId ?? ''}
          renderItem={({ item }) => <AthleteRow item={item} />}
          ItemSeparatorComponent={() => <View style={styles.separator} />}
          contentContainerStyle={styles.list}
          keyboardShouldPersistTaps="handled"
          ListFooterComponent={
            totalPages > 0 ? (
              <View style={styles.pager}>
                <Pagination
                  page={page}
                  totalPages={totalPages}
                  onChange={goToPage}
                  disabled={result.isFetching}
                  testID="athletes-pagination"
                />
                {result.isPlaceholderData ? (
                  <ActivityIndicator size="small" color={colors.primary} />
                ) : (
                  <Text style={styles.pageInfo} testID="athletes-page-info">
                    {t('social.athletes.pageInfo', { page: page + 1, total: totalPages, count: result.totalElements })}
                  </Text>
                )}
              </View>
            ) : undefined
          }
          ListEmptyComponent={
            <Text variant="bodySm" color={colors.muted} align="center" style={styles.hint} testID="athletes-empty">
              {result.error
                ? getErrorMessage(result.error)
                : filter === 'friends'
                  ? t('social.athletes.emptyFriends')
                  : searching
                    ? t('social.athletes.emptySearch')
                    : t('social.athletes.emptySuggestions')}
            </Text>
          }
          testID="athletes-list"
        />
      )}
    </SafeAreaView>
  );
}

const ACTION_OF: Partial<Record<RelationshipStatus, RelationAction>> = {
  NONE: 'request',
  REQUEST_SENT: 'cancel',
  REQUEST_RECEIVED: 'accept',
};

function AthleteRow({ item }: { item: UserSearchItem }) {
  const styles = useStyles();
  const { t } = useTranslation();
  const relation = useRelationAction();
  const userId = item.user?.userId ?? '';
  // Đổi ngay trên dòng sau khi bấm, không chờ tải lại danh sách
  const [status, setStatus] = useState<RelationshipStatus>(item.relationship ?? 'NONE');
  const label =
    status === 'FRIEND'
      ? t('social.athletes.friend')
      : status === 'REQUEST_SENT'
        ? t('social.athletes.requestSent')
        : status === 'REQUEST_RECEIVED'
          ? t('social.athletes.accept')
          : t('social.athletes.addFriend');
  const openProfile = () => router.push({ pathname: '/social/friend/[userId]', params: { userId } });

  const onAction = async () => {
    const action = ACTION_OF[status];
    if (!action) {
      openProfile();
      return;
    }
    try {
      await relation.mutateAsync({ action, userId });
      setStatus(action === 'request' ? 'REQUEST_SENT' : action === 'cancel' ? 'NONE' : 'FRIEND');
    } catch (e) {
      toast.error(getErrorMessage(e));
    }
  };

  return (
    <View style={styles.row} testID={`athlete-${userId}`}>
      <Pressable accessibilityRole="button" onPress={openProfile} style={styles.person}>
        <Avatar name={item.user?.displayName} uri={item.user?.avatarUrl} size={sizes.avatar + spacing.md} />
        <Text style={styles.name} numberOfLines={1}>
          {item.user?.displayName ?? ''}
        </Text>
      </Pressable>
      <Pressable
        accessibilityRole="button"
        accessibilityState={{ busy: relation.isPending }}
        disabled={relation.isPending}
        onPress={() => void onAction()}
        style={({ pressed }) => [styles.action, status === 'FRIEND' && styles.actionMuted, pressed && styles.pressed]}
        testID={`athlete-action-${userId}`}
      >
        {relation.isPending ? <ActivityIndicator size="small" /> : <Text style={styles.actionText}>{label}</Text>}
      </Pressable>
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    safe: { flex: 1, backgroundColor: colors.paper },
    header: {
      flexDirection: 'row',
      alignItems: 'center',
      height: sizes.header,
      paddingHorizontal: spacing.sm,
      borderBottomWidth: sizes.border,
      borderBottomColor: colors.line,
    },
    back: { width: sizes.touch, height: sizes.touch, alignItems: 'center', justifyContent: 'center' },
    title: { flex: 1, textAlign: 'center', fontFamily: fonts.bold, fontSize: fontSizes.xl, color: colors.ink },
    searchRow: { paddingHorizontal: spacing.screen, paddingTop: spacing.lg, paddingBottom: spacing.sm },
    filters: { flexDirection: 'row', gap: spacing.sm, paddingHorizontal: spacing.screen, paddingBottom: spacing.md },
    searchBox: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      height: sizes.input,
      paddingHorizontal: spacing.lg,
      borderRadius: radius.input,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
    },
    input: { flex: 1, fontFamily: fonts.regular, fontSize: fontSizes.lg, color: colors.ink, paddingVertical: 0 },
    list: { paddingHorizontal: spacing.screen, paddingBottom: spacing.xxxl },
    separator: { height: sizes.border, backgroundColor: colors.line },
    row: { flexDirection: 'row', alignItems: 'center', gap: spacing.md, paddingVertical: spacing.md },
    person: { flex: 1, flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    name: { flex: 1, fontFamily: fonts.semibold, fontSize: fontSizes.lg, color: colors.ink },
    action: {
      minWidth: 112,
      height: sizes.touch,
      paddingHorizontal: spacing.lg,
      borderRadius: radius.input,
      backgroundColor: colors.primarySoft,
      alignItems: 'center',
      justifyContent: 'center',
    },
    actionMuted: { backgroundColor: colors.chip },
    actionText: { fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.primary },
    pressed: { opacity: 0.8 },
    pager: { alignItems: 'center', paddingTop: spacing.md },
    pageInfo: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    hint: { marginTop: spacing.xxl, paddingHorizontal: spacing.xl },
  });
}
