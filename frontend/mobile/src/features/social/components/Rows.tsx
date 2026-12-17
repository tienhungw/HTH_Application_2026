import { Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Avatar, Button, Text } from '@/components/ui';
import { radius, sizes, spacing } from '@/constants/theme';
import { vnDayMonthYear } from '@/utils/vnTime';
import type { Friend, FriendRequest, UserSearchItem } from '../types';
import { RelationshipButton } from './RelationshipButton';
import { useTheme } from '@/hooks/useTheme';

/**
 * Dòng danh sách của F1 / C2 (F1-Friends.dc.html, C2-Search.dc.html). Avatar có chấm online lục / offline xám (U2,
 * không dùng đỏ); "Bạn từ dd/MM/yyyy" (D4: không có "x km tuần này").
 */
export function FriendRow({
  friend,
  onPress,
  onInvite,
  onMore,
}: {
  friend: Friend;
  onPress: () => void;
  onInvite: () => void;
  onMore: () => void;
}) {
  const styles = useStyles();
  const { t } = useTranslation();
  const u = friend.user;
  return (
    <Pressable accessibilityRole="button" onPress={onPress} style={styles.row} testID={`friend-${u?.userId}`}>
      <Avatar
        name={u?.displayName}
        uri={u?.avatarUrl}
        online={friend.online === true}
        testID={`friend-avatar-${u?.userId}`}
      />
      <View style={styles.body}>
        <Text variant="body" weight="semibold" numberOfLines={1}>
          {u?.displayName ?? ''}
        </Text>
        {friend.friendsSince ? (
          <Text variant="caption">{t('social.friends.since', { date: vnDayMonthYear(friend.friendsSince) })}</Text>
        ) : null}
      </View>
      <Button
        title={t('social.friends.invite')}
        variant="secondary"
        onPress={onInvite}
        testID={`friend-invite-${u?.userId}`}
      />
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={t('social.more')}
        onPress={onMore}
        hitSlop={8}
        style={styles.more}
        testID={`friend-more-${u?.userId}`}
      >
        <Text style={styles.moreText}>⋯</Text>
      </Pressable>
    </Pressable>
  );
}

export function FriendRequestRow({
  request,
  onPress,
  onAccept,
  onDecline,
  onCancel,
  busy,
}: {
  request: FriendRequest;
  onPress: () => void;
  onAccept?: () => void;
  onDecline?: () => void;
  onCancel?: () => void;
  busy?: boolean;
}) {
  const styles = useStyles();
  const { t } = useTranslation();
  const u = request.user;
  return (
    <Pressable accessibilityRole="button" onPress={onPress} style={styles.row} testID={`request-${u?.userId}`}>
      <Avatar name={u?.displayName} uri={u?.avatarUrl} />
      <View style={styles.body}>
        <Text variant="body" weight="semibold" numberOfLines={1}>
          {u?.displayName ?? ''}
        </Text>
        <Text variant="caption">
          {request.sentByMe ? t('social.requests.sentHint') : t('social.requests.receivedHint')}
        </Text>
        <View style={styles.actions}>
          {onAccept ? (
            <Button
              title={t('social.relation.accept')}
              onPress={onAccept}
              loading={busy}
              testID={`request-accept-${u?.userId}`}
            />
          ) : null}
          {onDecline ? (
            <Button
              title={t('social.requests.decline')}
              variant="secondary"
              onPress={onDecline}
              disabled={busy}
              testID={`request-decline-${u?.userId}`}
            />
          ) : null}
          {onCancel ? (
            <Button
              title={t('social.requests.cancel')}
              variant="secondary"
              onPress={onCancel}
              loading={busy}
              testID={`request-cancel-${u?.userId}`}
            />
          ) : null}
        </View>
      </View>
    </Pressable>
  );
}

export function UserSearchRow({ item, onPress }: { item: UserSearchItem; onPress: () => void }) {
  const styles = useStyles();
  const { t } = useTranslation();
  const u = item.user;
  const status = item.relationship ?? 'NONE';
  return (
    <Pressable accessibilityRole="button" onPress={onPress} style={styles.row} testID={`search-${u?.userId}`}>
      <Avatar name={u?.displayName} uri={u?.avatarUrl} />
      <View style={styles.body}>
        <Text variant="body" weight="semibold" numberOfLines={1}>
          {u?.displayName ?? ''}
        </Text>
        {status !== 'NONE' && status !== 'FRIEND' ? (
          <Text variant="caption">{t(`social.relation.state.${status}`)}</Text>
        ) : null}
      </View>
      {u?.userId ? (
        <RelationshipButton userId={u.userId} relationship={status} testID={`search-relation-${u.userId}`} />
      ) : null}
    </Pressable>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    row: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      paddingVertical: spacing.md,
      paddingHorizontal: spacing.screen,
      borderBottomWidth: sizes.border,
      borderBottomColor: colors.line,
    },
    body: { flex: 1, minWidth: 0, gap: spacing.xxs },
    actions: { flexDirection: 'row', gap: spacing.sm, marginTop: spacing.xs },
    more: {
      width: sizes.touch,
      height: sizes.touch,
      alignItems: 'center',
      justifyContent: 'center',
      borderRadius: radius.sm,
    },
    moreText: { fontSize: 22, color: colors.muted },
  });
}
