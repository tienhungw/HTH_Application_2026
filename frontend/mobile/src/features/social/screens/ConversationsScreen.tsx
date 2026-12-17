import { useMemo, useState } from 'react';
import { ActivityIndicator, FlatList, RefreshControl, StyleSheet } from 'react-native';
import { router } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { ErrorState, Header, Screen, Text } from '@/components/ui';
import { spacing } from '@/constants/theme';
import { useMyProfile } from '@/features/profile';
import { getErrorMessage } from '@/lib/errors';
import { useSession } from '@/stores/session';
import { ConversationRow } from '../components/ChatParts';
import { useConversations } from '../hooks';
import { useTheme } from '@/hooks/useTheme';

/**
 * F2 Danh sách hội thoại (icon chat ở Trang chủ): GET /chats/conversations cuộn vô hạn. Tin mới qua /user/queue/messages
 * (ChatRealtime) cập nhật tin cuối, đưa hội thoại lên đầu, tăng unread.
 */
export function ConversationsScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const list = useConversations();
  const accountId = useSession((s) => s.account?.id ?? null);
  const myId = useMyProfile().data?.userId ?? accountId;
  const [now] = useState(() => Date.now());
  const items = useMemo(() => (list.data?.pages ?? []).flatMap((p) => p.items ?? []), [list.data]);

  let body;
  if (list.isPending) {
    body = <ActivityIndicator style={styles.loading} color={colors.primary} />;
  } else if (list.isError && items.length === 0) {
    body = (
      <ErrorState
        title={t('social.chat.listError')}
        message={getErrorMessage(list.error)}
        actionLabel={t('common.retry')}
        onAction={() => void list.refetch()}
      />
    );
  } else {
    body = (
      <FlatList
        data={items}
        keyExtractor={(c) => c.id ?? ''}
        renderItem={({ item }) => (
          <ConversationRow
            conversation={item}
            myId={myId}
            now={now}
            onPress={() =>
              item.id && router.push({ pathname: '/social/chat/[conversationId]', params: { conversationId: item.id } })
            }
          />
        )}
        onEndReachedThreshold={0.4}
        onEndReached={() => {
          if (list.hasNextPage && !list.isFetchingNextPage) {
            void list.fetchNextPage();
          }
        }}
        refreshControl={<RefreshControl refreshing={list.isRefetching} onRefresh={() => void list.refetch()} />}
        ListEmptyComponent={
          <Text variant="bodySm" color={colors.muted} align="center" style={styles.empty}>
            {t('social.chat.empty')}
          </Text>
        }
        testID="conversations"
      />
    );
  }
  return (
    <Screen header={<Header title={t('screens.chat')} />} padded={false} edges={['top', 'bottom']}>
      {body}
    </Screen>
  );
}

function useStyles() {
  return StyleSheet.create({
    loading: { marginTop: spacing.xxxl },
    empty: { marginTop: spacing.xxxl, paddingHorizontal: spacing.xl },
  });
}
