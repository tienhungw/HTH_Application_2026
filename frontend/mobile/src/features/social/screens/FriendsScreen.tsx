import { useRef, useState } from 'react';
import { ActivityIndicator, FlatList, Pressable, RefreshControl, StyleSheet, View } from 'react-native';
import { router } from 'expo-router';
import { useQueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { SafeAreaView } from 'react-native-safe-area-context';
import { Button, Chip, Dialog, Icon, Input, Pagination, Sheet, Text, toast } from '@/components/ui';
import { fonts, fontSizes, sizes, spacing } from '@/constants/theme';
import { useDebouncedValue } from '@/hooks/useDebouncedValue';
import { usePageState } from '@/hooks/usePageState';
import { getErrorMessage } from '@/lib/errors';
import { FriendRequestRow, FriendRow } from '../components/Rows';
import {
  invalidateRelations,
  openConversationWith,
  PAGE_SIZE,
  runRelationAction,
  useFriendRequestsPage,
  useFriendsPage,
} from '../hooks';
import type { Friend, FriendRequest } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * F1 Bạn bè (F1-Friends.dc.html): "Bạn bè · N" / "Lời mời" (badge số lời mời đã nhận) / lối vào "Lịch hẹn chạy" (F6).
 * - Bạn bè: GET /friends?keyword (lọc debounce 400 ms), chấm online / offline (U2), "Bạn từ dd/MM/yyyy" (D4), nút
 *   "Mời chạy" → F5, menu ⋯: Nhắn tin, Xem hồ sơ, Hủy kết bạn (hỏi lại).
 * - Lời mời: Đã nhận (Chấp nhận / Từ chối) / Đã gửi (Thu hồi).
 * Cả hai danh sách tải theo trang 20 người, thanh chuyển trang ở cuối (đổi từ khóa / Đã nhận ↔ Đã gửi → về trang 1).
 * Thông báo FRIEND_REQUEST_* qua socket làm mới danh sách (ChatRealtime).
 */
type Tab = 'friends' | 'requests';

export function FriendsScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const client = useQueryClient();
  const [tab, setTab] = useState<Tab>('friends');
  const [direction, setDirection] = useState<'RECEIVED' | 'SENT'>('RECEIVED');
  const [filter, setFilter] = useState('');
  const keyword = useDebouncedValue(filter.trim(), 400);
  const friendPaging = usePageState(keyword);
  const requestPaging = usePageState(direction);
  const friends = useFriendsPage(keyword, friendPaging.page);
  // Trang 0 lời mời đã nhận: luôn tải để hiện số trên chip "Lời mời"; trùng khóa với trang đầu của tab Đã nhận
  const receivedHead = useFriendRequestsPage('RECEIVED', 0);
  const requests = useFriendRequestsPage(direction, requestPaging.page, tab === 'requests');
  const friendList = useRef<FlatList<Friend>>(null);
  const requestList = useRef<FlatList<FriendRequest>>(null);
  const [menu, setMenu] = useState<Friend | null>(null);
  const [unfriendTarget, setUnfriendTarget] = useState<Friend | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);

  const friendItems = friends.data?.items ?? [];
  const requestItems = requests.data?.items ?? [];
  // Tổng bạn bè chỉ đúng khi không lọc theo tên; đang lọc thì là số khớp
  const friendCount = friends.data?.totalElements ?? friendItems.length;
  const receivedCount = receivedHead.data?.totalElements ?? 0;
  friendPaging.clamp(friends.data?.totalPages ?? 0, friends.isSuccess && !friends.isPlaceholderData);
  requestPaging.clamp(requests.data?.totalPages ?? 0, requests.isSuccess && !requests.isPlaceholderData);

  const act = async (action: 'accept' | 'decline' | 'cancel' | 'unfriend', userId: string) => {
    setBusyId(userId);
    try {
      await runRelationAction(action, userId);
    } catch (e) {
      toast.error(getErrorMessage(e));
    } finally {
      setBusyId(null);
      invalidateRelations(client);
    }
  };

  const openChat = async (userId: string) => {
    try {
      await openConversationWith(userId);
    } catch (e) {
      toast.error(getErrorMessage(e));
    }
  };

  const toProfile = (userId?: string) =>
    userId && router.push({ pathname: '/social/friend/[userId]', params: { userId } });

  return (
    <SafeAreaView style={styles.safe} edges={['top']}>
      <View style={styles.header}>
        <Text style={styles.title}>{t('social.friends.title')}</Text>
        <Pressable
          accessibilityRole="button"
          accessibilityLabel={t('social.search.title')}
          onPress={() => router.push('/search')}
          style={styles.iconBtn}
          testID="friends-search"
        >
          <Icon name="search" />
        </Pressable>
      </View>
      <View style={styles.tabs}>
        <Chip
          label={t('social.friends.tab', { count: friendCount })}
          selected={tab === 'friends'}
          onPress={() => setTab('friends')}
          testID="friends-tab-friends"
        />
        <Chip
          label={receivedCount > 0 ? t('social.requests.tabCount', { count: receivedCount }) : t('social.requests.tab')}
          selected={tab === 'requests'}
          onPress={() => setTab('requests')}
          testID="friends-tab-requests"
        />
        <Chip
          label={t('screens.runDates')}
          onPress={() => router.push('/social/run-dates')}
          testID="friends-run-dates"
        />
      </View>

      {tab === 'friends' ? (
        <>
          <View style={styles.filter}>
            <Input label={t('social.friends.filter')} value={filter} onChangeText={setFilter} testID="friends-filter" />
          </View>
          {friends.isPending ? (
            <ActivityIndicator style={styles.loading} color={colors.primary} />
          ) : (
            <FlatList
              ref={friendList}
              data={friendItems}
              initialNumToRender={PAGE_SIZE}
              keyExtractor={(f) => f.user?.userId ?? ''}
              renderItem={({ item }) => (
                <FriendRow
                  friend={item}
                  onPress={() => toProfile(item.user?.userId)}
                  onInvite={() =>
                    item.user?.userId && router.push({ pathname: '/run/goal', params: { invite: item.user.userId } })
                  }
                  onMore={() => setMenu(item)}
                />
              )}
              refreshControl={
                <RefreshControl
                  refreshing={friends.isRefetching && !friends.isPlaceholderData}
                  onRefresh={() => void friends.refetch()}
                />
              }
              ListFooterComponent={
                <PageBar
                  page={friendPaging.page}
                  totalPages={friends.data?.totalPages ?? 0}
                  total={friends.data?.totalElements ?? 0}
                  loading={friends.isPlaceholderData}
                  busy={friends.isFetching}
                  onChange={(next) => {
                    friendPaging.setPage(next);
                    friendList.current?.scrollToOffset({ offset: 0, animated: true });
                  }}
                  testID="friends-pagination"
                />
              }
              ListEmptyComponent={
                <View style={styles.empty} testID="friends-empty">
                  <Text variant="bodySm" color={colors.muted} align="center">
                    {friends.isError ? getErrorMessage(friends.error) : t('social.friends.empty')}
                  </Text>
                  <Button
                    title={t('social.friends.find')}
                    onPress={() => router.push('/search')}
                    testID="friends-find"
                  />
                </View>
              }
              testID="friends-list"
            />
          )}
        </>
      ) : (
        <>
          <View style={styles.tabs}>
            <Chip
              label={t('social.requests.received')}
              tone="dark"
              selected={direction === 'RECEIVED'}
              onPress={() => setDirection('RECEIVED')}
              testID="requests-received"
            />
            <Chip
              label={t('social.requests.sent')}
              tone="dark"
              selected={direction === 'SENT'}
              onPress={() => setDirection('SENT')}
              testID="requests-sent"
            />
          </View>
          <FlatList
            ref={requestList}
            data={requestItems}
            initialNumToRender={PAGE_SIZE}
            keyExtractor={(r) => r.user?.userId ?? ''}
            renderItem={({ item }) => {
              const userId = item.user?.userId ?? '';
              return direction === 'RECEIVED' ? (
                <FriendRequestRow
                  request={item}
                  busy={busyId === userId}
                  onPress={() => toProfile(userId)}
                  onAccept={() => void act('accept', userId)}
                  onDecline={() => void act('decline', userId)}
                />
              ) : (
                <FriendRequestRow
                  request={item}
                  busy={busyId === userId}
                  onPress={() => toProfile(userId)}
                  onCancel={() => void act('cancel', userId)}
                />
              );
            }}
            refreshControl={
              <RefreshControl
                refreshing={requests.isRefetching && !requests.isPlaceholderData}
                onRefresh={() => void requests.refetch()}
              />
            }
            ListFooterComponent={
              <PageBar
                page={requestPaging.page}
                totalPages={requests.data?.totalPages ?? 0}
                total={requests.data?.totalElements ?? 0}
                loading={requests.isPlaceholderData}
                busy={requests.isFetching}
                onChange={(next) => {
                  requestPaging.setPage(next);
                  requestList.current?.scrollToOffset({ offset: 0, animated: true });
                }}
                testID="requests-pagination"
              />
            }
            ListEmptyComponent={
              <Text variant="bodySm" color={colors.muted} align="center" style={styles.emptyText}>
                {t('social.requests.empty')}
              </Text>
            }
            testID="requests-list"
          />
        </>
      )}

      <Sheet visible={menu !== null} onClose={() => setMenu(null)} title={menu?.user?.displayName} testID="friend-menu">
        <Button
          title={t('social.friends.message')}
          variant="secondary"
          onPress={() => {
            const id = menu?.user?.userId;
            setMenu(null);
            if (id) {
              void openChat(id);
            }
          }}
          testID="friend-menu-message"
        />
        <Button
          title={t('social.friends.profile')}
          variant="secondary"
          onPress={() => {
            const id = menu?.user?.userId;
            setMenu(null);
            toProfile(id);
          }}
        />
        <Button
          title={t('social.friends.unfriend')}
          variant="danger-outline"
          onPress={() => {
            setUnfriendTarget(menu);
            setMenu(null);
          }}
          testID="friend-menu-unfriend"
        />
      </Sheet>
      <Dialog
        visible={unfriendTarget !== null}
        title={t('social.friends.unfriendTitle', { name: unfriendTarget?.user?.displayName ?? '' })}
        message={t('social.friends.unfriendMessage')}
        confirmLabel={t('social.friends.unfriend')}
        confirmVariant="danger-outline"
        cancelLabel={t('common.cancel')}
        onConfirm={() => {
          const id = unfriendTarget?.user?.userId;
          setUnfriendTarget(null);
          if (id) {
            void act('unfriend', id);
          }
        }}
        onCancel={() => setUnfriendTarget(null)}
        testID="unfriend-dialog"
      />
    </SafeAreaView>
  );
}

/** Thanh chuyển trang + dòng "Trang x / y · n người" ở cuối danh sách. Ẩn khi danh sách trống. */
function PageBar({
  page,
  totalPages,
  total,
  loading,
  busy,
  onChange,
  testID,
}: {
  page: number;
  totalPages: number;
  total: number;
  loading: boolean;
  busy: boolean;
  onChange: (page: number) => void;
  testID: string;
}) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  if (totalPages < 1) return null;
  return (
    <View style={styles.pager}>
      <Pagination page={page} totalPages={totalPages} onChange={onChange} disabled={busy} testID={testID} />
      {loading ? (
        <ActivityIndicator size="small" color={colors.primary} />
      ) : (
        <Text style={styles.pageInfo} testID={`${testID}-info`}>
          {t('social.athletes.pageInfo', { page: page + 1, total: totalPages, count: total })}
        </Text>
      )}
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
      justifyContent: 'space-between',
      paddingLeft: spacing.screen,
      paddingRight: spacing.sm,
      height: sizes.header,
    },
    title: { fontFamily: fonts.bold, fontSize: fontSizes.h2, color: colors.ink },
    iconBtn: { width: sizes.touch, height: sizes.touch, alignItems: 'center', justifyContent: 'center' },
    tabs: {
      flexDirection: 'row',
      gap: spacing.sm,
      paddingHorizontal: spacing.screen,
      paddingBottom: spacing.sm,
      flexWrap: 'wrap',
    },
    filter: { paddingHorizontal: spacing.screen, paddingBottom: spacing.sm },
    loading: { marginTop: spacing.xxxl },
    empty: { padding: spacing.xxl, gap: spacing.md },
    emptyText: { marginTop: spacing.xxl },
    pager: { alignItems: 'center', paddingTop: spacing.md, paddingBottom: spacing.xxl },
    pageInfo: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
  });
}
