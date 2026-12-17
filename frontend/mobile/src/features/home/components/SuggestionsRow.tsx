import { useState } from 'react';
import { FlatList, Pressable, StyleSheet, View } from 'react-native';
import { router } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { Avatar, Button, Text, toast } from '@/components/ui';
import { fonts, fontSizes, radius, shadows, sizes, spacing } from '@/constants/theme';
import { useRelationAction } from '@/features/social';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage } from '@/lib/errors';

/**
 * "Gợi ý cho bạn": thẻ người dùng cuộn ngang (avatar, tên, nút Kết bạn). Bấm Kết bạn → gửi lời mời, nút chuyển
 * "Đã gửi lời mời". Bấm avatar / tên → hồ sơ.
 */
export type SuggestedUser = { userId: string; displayName?: string | null; avatarUrl?: string | null };

const CARD_W = 164;

function SuggestionCard({ user }: { user: SuggestedUser }) {
  const styles = useStyles();
  const { t } = useTranslation();
  const relation = useRelationAction();
  const [sent, setSent] = useState(false);
  const add = async () => {
    try {
      await relation.mutateAsync({ action: 'request', userId: user.userId });
      setSent(true);
    } catch (e) {
      toast.error(getErrorMessage(e));
    }
  };
  return (
    <View style={styles.card} testID={`suggestion-${user.userId}`}>
      <Pressable
        accessibilityRole="button"
        onPress={() => router.push({ pathname: '/social/friend/[userId]', params: { userId: user.userId } })}
        style={styles.person}
      >
        <Avatar name={user.displayName} uri={user.avatarUrl} size={sizes.avatarLg + spacing.sm} />
        <Text style={styles.name} numberOfLines={1}>
          {user.displayName ?? ''}
        </Text>
      </Pressable>
      <Button
        title={sent ? t('home.requestSent') : t('home.addFriend')}
        variant={sent ? 'secondary' : 'primary'}
        disabled={sent}
        loading={relation.isPending}
        onPress={() => void add()}
        style={styles.button}
        testID={`suggestion-add-${user.userId}`}
      />
    </View>
  );
}

export function SuggestionsRow({ users }: { users: SuggestedUser[] }) {
  const styles = useStyles();
  return (
    <FlatList
      horizontal
      data={users}
      keyExtractor={(u) => u.userId}
      renderItem={({ item }) => <SuggestionCard user={item} />}
      showsHorizontalScrollIndicator={false}
      contentContainerStyle={styles.list}
      testID="home-suggestions"
    />
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    list: { paddingHorizontal: spacing.screen, gap: spacing.md, paddingBottom: spacing.sm },
    card: {
      width: CARD_W,
      padding: spacing.lg,
      gap: spacing.md,
      alignItems: 'center',
      borderRadius: radius.cardLg,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
      ...shadows.card,
    },
    person: { alignItems: 'center', gap: spacing.md, alignSelf: 'stretch' },
    name: { fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.ink, textAlign: 'center' },
    button: { alignSelf: 'stretch', height: sizes.touch - spacing.xxs, paddingHorizontal: spacing.sm },
  });
}
