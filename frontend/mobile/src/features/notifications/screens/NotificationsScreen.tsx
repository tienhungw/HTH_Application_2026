import { useEffect, useMemo, useRef, useState } from 'react';
import { ActivityIndicator, Pressable, RefreshControl, SectionList, StyleSheet, View } from 'react-native';
import { useQueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Chip, ErrorState, Header, Screen, Text, toast } from '@/components/ui';
import { fonts, fontSizes, radius, shadows, sizes, spacing } from '@/constants/theme';
import { getErrorMessage } from '@/lib/errors';
import { vnDateString } from '@/utils/vnTime';
import { NotificationRow } from '../components/NotificationRow';
import {
  deleteNotification,
  navigateToTarget,
  removeFromCache,
  useMarkAllRead,
  useMarkRead,
  useNotificationList,
} from '../hooks';
import { groupOf, resolveNotificationTarget, type NotificationGroup } from '../routing';
import type { AppNotification } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * C3 Thông báo (C3-Notifications.dc.html): tab Tất cả / Bạn bè / CLB / Hệ thống (D5, nhóm theo type phía app), nhóm
 * "Hôm nay" / "Trước đó". GET /notifications cuộn vô hạn. Thông báo mới qua /ws/social được SocialSocketProvider chèn
 * đầu danh sách.
 * - Bấm: PATCH /{id}/read (lạc quan, badge giảm ngay) → điều hướng theo resolveNotificationTarget (không xác định thì ở
 *   lại).
 * - "Đọc tất cả": PATCH /read-all. Vuốt trái: bỏ khỏi danh sách, hoàn tác trong 3 giây rồi mới gọi DELETE.
 */
type Tab = 'all' | NotificationGroup;
const TABS: Tab[] = ['all', 'friends', 'clubs', 'system'];
const UNDO_MS = 3000;

export function NotificationsScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const client = useQueryClient();
  const list = useNotificationList();
  const markRead = useMarkRead();
  const markAll = useMarkAllRead();
  const [tab, setTab] = useState<Tab>('all');
  const [undo, setUndo] = useState<{ id: number; restore: () => void } | null>(null);
  const undoTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  // Rời màn khi còn đang chờ hoàn tác: xóa thật
  const pendingDelete = useRef<number | null>(null);
  useEffect(
    () => () => {
      if (undoTimer.current) {
        clearTimeout(undoTimer.current);
      }
      if (pendingDelete.current !== null) {
        void deleteNotification(pendingDelete.current).catch(() => undefined);
      }
    },
    [],
  );

  const items = useMemo(() => (list.data?.pages ?? []).flatMap((p) => p.items ?? []), [list.data]);
  const [today] = useState(() => vnDateString(Date.now()));
  const sections = useMemo(() => {
    const filtered = items.filter((n) => tab === 'all' || groupOf(n.type) === tab);
    const todays = filtered.filter((n) => n.createdAt && vnDateString(n.createdAt) === today);
    const older = filtered.filter((n) => !n.createdAt || vnDateString(n.createdAt) !== today);
    return [
      { key: 'today', title: t('notifications.today'), data: todays },
      { key: 'older', title: t('notifications.older'), data: older },
    ].filter((s) => s.data.length > 0);
  }, [items, tab, today, t]);

  const onPress = (n: AppNotification) => {
    if (!n.read) {
      markRead.mutate(n);
    }
    void navigateToTarget(resolveNotificationTarget(n));
  };

  const commitDelete = (id: number) => {
    pendingDelete.current = null;
    deleteNotification(id).catch((e: unknown) => {
      toast.error(getErrorMessage(e));
      void list.refetch();
    });
  };

  const onDelete = (n: AppNotification) => {
    if (n.id === undefined) {
      return;
    }
    // Đang chờ hoàn tác một thông báo khác: xóa thật thông báo đó ngay
    if (undoTimer.current && pendingDelete.current !== null) {
      clearTimeout(undoTimer.current);
      commitDelete(pendingDelete.current);
    }
    const id = n.id;
    const restore = removeFromCache(client, id);
    pendingDelete.current = id;
    setUndo({ id, restore });
    undoTimer.current = setTimeout(() => {
      undoTimer.current = null;
      setUndo(null);
      commitDelete(id);
    }, UNDO_MS);
  };

  const onUndo = () => {
    if (!undo) {
      return;
    }
    if (undoTimer.current) {
      clearTimeout(undoTimer.current);
      undoTimer.current = null;
    }
    pendingDelete.current = null;
    undo.restore();
    setUndo(null);
  };

  let body;
  if (list.isPending) {
    body = <ActivityIndicator style={styles.loading} color={colors.primary} />;
  } else if (list.isError && items.length === 0) {
    body = (
      <ErrorState
        title={t('notifications.loadError')}
        message={getErrorMessage(list.error)}
        actionLabel={t('common.retry')}
        onAction={() => void list.refetch()}
      />
    );
  } else {
    body = (
      <SectionList
        sections={sections}
        keyExtractor={(n) => String(n.id)}
        renderSectionHeader={({ section }) => (
          <Text variant="overline" style={styles.sectionHeader}>
            {section.title}
          </Text>
        )}
        renderItem={({ item }) => <NotificationRow item={item} onPress={onPress} onDelete={onDelete} />}
        stickySectionHeadersEnabled={false}
        onEndReachedThreshold={0.4}
        onEndReached={() => {
          if (list.hasNextPage && !list.isFetchingNextPage) {
            void list.fetchNextPage();
          }
        }}
        refreshControl={<RefreshControl refreshing={list.isRefetching} onRefresh={() => void list.refetch()} />}
        ListEmptyComponent={
          <Text variant="bodySm" color={colors.muted} align="center" style={styles.empty} testID="notifications-empty">
            {t('notifications.empty')}
          </Text>
        }
        ListFooterComponent={
          list.isFetchingNextPage ? <ActivityIndicator style={styles.more} color={colors.muted} /> : undefined
        }
        contentContainerStyle={styles.list}
        testID="notifications-list"
      />
    );
  }

  return (
    <Screen
      header={
        <Header
          title={t('notifications.title')}
          right={
            <Pressable
              accessibilityRole="button"
              onPress={() => markAll.mutate()}
              style={styles.readAll}
              testID="notifications-read-all"
            >
              <Text style={styles.readAllText}>{t('notifications.readAll')}</Text>
            </Pressable>
          }
        />
      }
      padded={false}
      edges={['top', 'bottom']}
    >
      <View style={styles.tabs} accessibilityRole="tablist">
        {TABS.map((key) => (
          <Chip
            key={key}
            label={t(`notifications.tabs.${key}`)}
            selected={tab === key}
            onPress={() => setTab(key)}
            testID={`notifications-tab-${key}`}
          />
        ))}
      </View>
      {body}
      {undo ? (
        <View style={styles.undo} testID="notifications-undo-bar">
          <Text variant="bodySm" color={colors.white} style={styles.flex}>
            {t('notifications.deleted')}
          </Text>
          <Pressable accessibilityRole="button" onPress={onUndo} hitSlop={12} testID="notifications-undo">
            <Text style={styles.undoText}>{t('notifications.undo')}</Text>
          </Pressable>
        </View>
      ) : null}
    </Screen>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    flex: { flex: 1 },
    tabs: {
      flexDirection: 'row',
      gap: spacing.sm,
      paddingHorizontal: spacing.screen,
      paddingBottom: spacing.sm + spacing.xxs,
    },
    loading: { marginTop: spacing.xxxl },
    more: { margin: spacing.lg },
    list: { paddingBottom: spacing.xxxl, flexGrow: 1 },
    sectionHeader: { paddingHorizontal: spacing.xl, paddingTop: spacing.xs, paddingBottom: spacing.sm },
    empty: { marginTop: spacing.xxxl },
    readAll: { minHeight: sizes.touch, justifyContent: 'center', paddingHorizontal: spacing.sm },
    readAllText: { fontFamily: fonts.semibold, fontSize: fontSizes.base, color: colors.primary },
    undo: {
      position: 'absolute',
      left: spacing.lg,
      right: spacing.lg,
      bottom: spacing.xl,
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      padding: spacing.md + spacing.xxs,
      borderRadius: radius.input,
      backgroundColor: colors.ink,
      ...shadows.card,
    },
    undoText: { fontFamily: fonts.bold, fontSize: fontSizes.md, color: colors.gold },
  });
}
