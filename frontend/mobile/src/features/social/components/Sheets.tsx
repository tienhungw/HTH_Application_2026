import { useMemo, useState } from 'react';
import { ActivityIndicator, FlatList, Pressable, StyleSheet, useWindowDimensions } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Avatar, Button, Input, Sheet, Text, toast } from '@/components/ui';
import { sizes, spacing } from '@/constants/theme';
import { useDebouncedValue } from '@/hooks/useDebouncedValue';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { useFriends, useReport } from '../hooks';
import { SOCIAL_LIMITS, SocialError, type Friend } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * ReportSheet: POST /reports {type: REPORT_USER | REPORT_MESSAGE, targetId, title (5–150), content (10–2000)}.
 * 4033 → "Bạn đã báo cáo quá nhiều, thử lại sau".
 */
export function ReportSheet({
  visible,
  type,
  targetId,
  onClose,
}: {
  visible: boolean;
  type: 'REPORT_USER' | 'REPORT_MESSAGE';
  targetId: string;
  onClose: () => void;
}) {
  const { t } = useTranslation();
  const report = useReport();
  const [title, setTitle] = useState('');
  const [content, setContent] = useState('');
  const valid =
    title.trim().length >= SOCIAL_LIMITS.reportTitleMin &&
    title.trim().length <= SOCIAL_LIMITS.reportTitleMax &&
    content.trim().length >= SOCIAL_LIMITS.reportContentMin &&
    content.trim().length <= SOCIAL_LIMITS.reportContentMax;

  const submit = async () => {
    try {
      await report.mutateAsync({ type, targetId, title: title.trim(), content: content.trim() });
      toast.show(t('social.report.sent'));
      setTitle('');
      setContent('');
      onClose();
    } catch (e) {
      toast.error(
        isApiError(e) && e.code === SocialError.REPORT_LIMIT_EXCEEDED ? t('social.report.limit') : getErrorMessage(e),
      );
    }
  };

  return (
    <Sheet
      visible={visible}
      onClose={onClose}
      title={t(type === 'REPORT_USER' ? 'social.report.userTitle' : 'social.report.messageTitle')}
      testID="report-sheet"
    >
      <Input
        label={t('social.report.title')}
        value={title}
        onChangeText={setTitle}
        maxLength={SOCIAL_LIMITS.reportTitleMax}
        testID="report-title"
      />
      <Input
        label={t('social.report.content')}
        value={content}
        onChangeText={setContent}
        multiline
        maxLength={SOCIAL_LIMITS.reportContentMax}
        hint={t('social.report.hint', { min: SOCIAL_LIMITS.reportContentMin })}
        testID="report-content"
      />
      <Button
        title={t('social.report.submit')}
        size="lg"
        disabled={!valid}
        loading={report.isPending}
        onPress={() => void submit()}
        testID="report-submit"
      />
    </Sheet>
  );
}

/** Chọn một người bạn (E8 "Chia sẻ"): danh sách bạn + ô lọc theo tên. */
export function FriendPickerSheet({
  visible,
  onClose,
  onPick,
  multiple = false,
  onPickMany,
  busy,
}: {
  visible: boolean;
  onClose: () => void;
  onPick: (friend: Friend) => void;
  multiple?: boolean;
  onPickMany?: (friends: Friend[]) => void;
  busy?: boolean;
}) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const { height } = useWindowDimensions();
  const [filter, setFilter] = useState('');
  const [selected, setSelected] = useState<Friend[]>([]);
  const keyword = useDebouncedValue(filter.trim(), 400);
  const friends = useFriends(keyword);
  const items = useMemo(() => (friends.data?.pages ?? []).flatMap((p) => p.items ?? []), [friends.data]);
  return (
    <Sheet
      visible={visible}
      onClose={onClose}
      title={t(multiple ? 'social.share.selectFriends' : 'social.share.title')}
      testID="friend-picker"
    >
      <Input label={t('social.friends.filter')} value={filter} onChangeText={setFilter} testID="friend-picker-filter" />
      {friends.isPending || busy ? (
        <ActivityIndicator color={colors.primary} />
      ) : (
        <FlatList
          style={{ maxHeight: height * 0.45 }}
          data={items}
          keyExtractor={(f) => f.user?.userId ?? ''}
          renderItem={({ item }) => (
            <Pressable
              accessibilityRole="button"
              onPress={() => {
                if (!multiple) {
                  onPick(item);
                  return;
                }
                setSelected((current) =>
                  current.some((friend) => friend.user?.userId === item.user?.userId)
                    ? current.filter((friend) => friend.user?.userId !== item.user?.userId)
                    : [...current, item],
                );
              }}
              style={styles.pick}
              testID={`pick-${item.user?.userId}`}
            >
              <Avatar name={item.user?.displayName} uri={item.user?.avatarUrl} online={item.online === true} />
              <Text variant="body" weight="semibold" style={styles.flex}>
                {item.user?.displayName ?? ''}
              </Text>
              {selected.some((friend) => friend.user?.userId === item.user?.userId) ? (
                <Text variant="label" color={colors.primaryDark}>
                  ✓
                </Text>
              ) : null}
            </Pressable>
          )}
          ListEmptyComponent={
            <Text variant="bodySm" color={colors.muted}>
              {t('social.friends.empty')}
            </Text>
          }
          onEndReached={() => {
            if (friends.hasNextPage && !friends.isFetchingNextPage) {
              void friends.fetchNextPage();
            }
          }}
        />
      )}
      {multiple ? (
        <Button
          title={t('social.share.inviteSelected', { count: selected.length })}
          disabled={!selected.length || busy}
          onPress={() => {
            onPickMany?.(selected);
            setSelected([]);
            onClose();
          }}
          testID="friend-picker-confirm"
        />
      ) : null}
    </Sheet>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    flex: { flex: 1 },
    pick: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      paddingVertical: spacing.sm + spacing.xxs,
      borderBottomWidth: sizes.border,
      borderBottomColor: colors.line,
    },
  });
}
