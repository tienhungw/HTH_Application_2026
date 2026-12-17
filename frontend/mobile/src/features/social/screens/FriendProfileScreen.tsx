import { useMemo, useState } from 'react';
import { ActivityIndicator, Pressable, RefreshControl, ScrollView, StyleSheet, View } from 'react-native';
import { router, useLocalSearchParams } from 'expo-router';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useTranslation } from 'react-i18next';
import Svg, { Defs, LinearGradient, Rect, Stop } from 'react-native-svg';
import { useQueryClient } from '@tanstack/react-query';
import { Avatar, Button, Dialog, ErrorState, Icon, Sheet, Text, toast } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { formatNumber } from '@/utils/format';
import { RunnerOverview } from '@/features/profile';
import { RelationshipButton } from '../components/RelationshipButton';
import { ReportSheet } from '../components/Sheets';
import {
  invalidateRelations,
  openConversationWith,
  runRelationAction,
  useFriends,
  usePublicProfile,
  useRelationship,
} from '../hooks';
import { SocialError } from '../types';

/**
 * F4 Hồ sơ vận động viên. GET /users/{id}, GET /social/users/{id}/relationship.
 * - Chưa là bạn: số bạn bè + nút theo quan hệ (Kết bạn / Đã gửi / Chấp nhận); hoạt động bị khoá ("Kết bạn để xem").
 * - Là bạn: số bạn bè + "Nhắn tin" (mở đoạn chat) + "Mời chạy" (chọn tuyến → lời mời, thẻ mời vào đoạn chat);
 *   Thống kê / Tiến trình và Danh sách hoạt động lấy từ GET /runs/users/{id}/... (chỉ bạn bè, 7016 khi không phải bạn).
 * Menu ⋯: Hủy kết bạn (hỏi lại), Báo cáo người dùng. 4001 / 3014 → "Không tìm thấy người dùng".
 */
export function FriendProfileScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const client = useQueryClient();
  const { userId } = useLocalSearchParams<{ userId: string }>();
  const profile = usePublicProfile(userId);
  const relationship = useRelationship(userId);
  const friends = useFriends('');
  const [menu, setMenu] = useState(false);
  const [confirm, setConfirm] = useState(false);
  const [report, setReport] = useState(false);

  const status = relationship.data?.relationship;
  const isFriend = status === 'FRIEND';
  const online = useMemo(
    () =>
      (friends.data?.pages ?? []).flatMap((p) => p.items ?? []).find((f) => f.user?.userId === userId)?.online === true,
    [friends.data, userId],
  );

  const notFound =
    isApiError(profile.error) &&
    (profile.error.code === SocialError.USER_NOT_FOUND || profile.error.code === SocialError.PROFILE_NOT_FOUND);
  const relNotFound = isApiError(relationship.error) && relationship.error.code === SocialError.USER_NOT_FOUND;

  const unfriend = async () => {
    setConfirm(false);
    if (!userId) return;
    try {
      await runRelationAction('unfriend', userId);
    } catch (e) {
      toast.error(getErrorMessage(e));
    } finally {
      invalidateRelations(client);
    }
  };

  const chat = async () => {
    if (!userId) return;
    try {
      await openConversationWith(userId);
    } catch (e) {
      toast.error(getErrorMessage(e));
    }
  };

  const refresh = () =>
    void Promise.all([profile.refetch(), relationship.refetch(), client.invalidateQueries({ queryKey: ['run'] })]);

  const topBar = (
    <View style={styles.topBar}>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={t('common.back')}
        onPress={() => router.back()}
        style={styles.iconBtn}
        testID="profile-back"
      >
        <Icon name="back" />
      </Pressable>
      {profile.isSuccess ? (
        <Pressable
          accessibilityRole="button"
          accessibilityLabel={t('social.more')}
          onPress={() => setMenu(true)}
          style={styles.iconBtn}
          testID="profile-more"
        >
          <Text style={styles.moreText}>⋯</Text>
        </Pressable>
      ) : null}
    </View>
  );

  if (profile.isPending || notFound || relNotFound || profile.isError) {
    return (
      <SafeAreaView style={styles.safe} edges={['top', 'bottom']}>
        {topBar}
        {profile.isPending ? (
          <ActivityIndicator style={styles.loading} color={colors.primary} />
        ) : notFound || relNotFound ? (
          <ErrorState
            title={t('social.profile.notFound')}
            actionLabel={t('common.back')}
            onAction={() => router.back()}
          />
        ) : (
          <ErrorState
            title={t('social.profile.loadError')}
            message={getErrorMessage(profile.error)}
            actionLabel={t('common.retry')}
            onAction={() => void profile.refetch()}
          />
        )}
      </SafeAreaView>
    );
  }

  const p = profile.data;
  const name = p?.displayName ?? relationship.data?.user?.displayName ?? '';

  return (
    <View style={styles.safe} testID="friend-profile">
      <ScrollView
        contentContainerStyle={styles.scroll}
        refreshControl={<RefreshControl refreshing={profile.isRefetching} onRefresh={refresh} />}
      >
        <SafeAreaView edges={['top']} style={styles.top}>
          <Svg style={StyleSheet.absoluteFill} preserveAspectRatio="none">
            <Defs>
              <LinearGradient id="friend-top" x1="0" y1="0" x2="0" y2="1">
                <Stop offset="0" stopColor={colors.primarySoft} />
                <Stop offset="1" stopColor={colors.paper} />
              </LinearGradient>
            </Defs>
            <Rect x={0} y={0} width="100%" height="100%" fill="url(#friend-top)" />
          </Svg>
          {topBar}
          <View style={styles.identityRow}>
            <View>
              <View style={styles.avatarRing}>
                <Avatar uri={p?.avatarUrl} name={name} size={76} />
              </View>
              {isFriend ? (
                <View
                  style={[styles.dot, { backgroundColor: online ? colors.success : colors.offline }]}
                  testID={online ? 'profile-online' : 'profile-offline'}
                />
              ) : null}
            </View>
            <View style={styles.identity}>
              <Text style={styles.name} numberOfLines={2}>
                {name}
              </Text>
              {p?.bio ? (
                <Text style={styles.bio} numberOfLines={2}>
                  {p.bio}
                </Text>
              ) : null}
            </View>
          </View>

          <View style={styles.counters}>
            <View style={styles.counter} testID="profile-friend-count">
              <Text style={styles.counterValue}>
                {relationship.data?.friendCount === undefined ? '—' : formatNumber(relationship.data.friendCount)}
              </Text>
              <Text style={styles.counterLabel}>{t('profile.home.friends')}</Text>
            </View>
            {!isFriend && status && userId ? (
              <View style={styles.relation}>
                <RelationshipButton
                  userId={userId}
                  relationship={status}
                  onChanged={() => invalidateRelations(client)}
                  testID="profile-relation"
                />
              </View>
            ) : null}
          </View>

          {isFriend && userId ? (
            <View style={styles.actions}>
              <View style={styles.flex}>
                <Button
                  title={t('social.friends.message')}
                  variant="secondary"
                  onPress={() => void chat()}
                  testID="profile-message"
                />
              </View>
              <View style={styles.flex}>
                <Button
                  title={t('social.friends.invite')}
                  onPress={() => router.push({ pathname: '/run/goal', params: { invite: userId } })}
                  testID="profile-invite"
                />
              </View>
            </View>
          ) : null}
        </SafeAreaView>

        <View style={styles.band} />
        {isFriend && userId ? (
          <RunnerOverview
            owner={userId}
            ownerName={name}
            ownerAvatar={p?.avatarUrl}
            onOpenRun={(runId) => router.push({ pathname: '/run/[runId]', params: { runId, ownerId: userId } })}
          />
        ) : relationship.isPending ? (
          <ActivityIndicator style={styles.loading} color={colors.primary} />
        ) : (
          <View style={styles.locked} testID="profile-locked">
            <View style={styles.lockCircle}>
              <Icon name="lock" size={40} color={colors.primary} />
            </View>
            <Text style={styles.lockTitle}>{t('social.profile.lockedTitle')}</Text>
            <Text style={styles.lockText}>{t('social.profile.lockedMessage', { name })}</Text>
          </View>
        )}
      </ScrollView>

      <Sheet visible={menu} onClose={() => setMenu(false)} testID="profile-menu">
        {isFriend ? (
          <Button
            title={t('social.friends.unfriend')}
            variant="danger-outline"
            onPress={() => {
              setMenu(false);
              setConfirm(true);
            }}
            testID="profile-unfriend"
          />
        ) : null}
        <Button
          title={t('social.report.user')}
          variant="secondary"
          onPress={() => {
            setMenu(false);
            setReport(true);
          }}
          testID="profile-report"
        />
      </Sheet>
      <Dialog
        visible={confirm}
        title={t('social.friends.unfriendTitle', { name })}
        message={t('social.friends.unfriendMessage')}
        confirmLabel={t('social.friends.unfriend')}
        confirmVariant="danger-outline"
        cancelLabel={t('common.cancel')}
        onConfirm={() => void unfriend()}
        onCancel={() => setConfirm(false)}
        testID="profile-unfriend-dialog"
      />
      {userId ? (
        <ReportSheet visible={report} type="REPORT_USER" targetId={userId} onClose={() => setReport(false)} />
      ) : null}
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    safe: { flex: 1, backgroundColor: colors.paper },
    loading: { marginTop: spacing.xxxl },
    scroll: { paddingBottom: spacing.xxxl },
    top: { paddingHorizontal: spacing.screen, paddingBottom: spacing.xl, gap: spacing.lg },
    topBar: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
    iconBtn: { width: sizes.touch, height: sizes.touch, alignItems: 'center', justifyContent: 'center' },
    moreText: { fontSize: 22, color: colors.ink },
    identityRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    avatarRing: {
      padding: 3,
      borderRadius: radius.pill,
      backgroundColor: colors.surface,
      borderWidth: sizes.border,
      borderColor: colors.line,
    },
    dot: {
      position: 'absolute',
      right: 4,
      bottom: 4,
      width: 16,
      height: 16,
      borderRadius: 8,
      borderWidth: 2,
      borderColor: colors.surface,
    },
    identity: { flex: 1, gap: spacing.xxs },
    name: { fontFamily: fonts.bold, fontSize: fontSizes.xxl, color: colors.ink },
    bio: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    counters: { flexDirection: 'row', alignItems: 'center', gap: spacing.lg },
    counter: { gap: spacing.xxs, minWidth: 80 },
    counterValue: { fontFamily: fonts.bold, fontSize: fontSizes.xxl, color: colors.ink },
    counterLabel: { fontFamily: fonts.regular, fontSize: fontSizes.base, color: colors.muted },
    relation: { flex: 1 },
    actions: { flexDirection: 'row', gap: spacing.sm },
    flex: { flex: 1 },
    band: { height: spacing.sm, backgroundColor: colors.chip },
    locked: { alignItems: 'center', gap: spacing.md, paddingVertical: spacing.xxxl, paddingHorizontal: spacing.screen },
    lockCircle: {
      width: 110,
      height: 110,
      borderRadius: radius.pill,
      backgroundColor: colors.primarySoft,
      alignItems: 'center',
      justifyContent: 'center',
    },
    lockTitle: { fontFamily: fonts.bold, fontSize: fontSizes.xl, color: colors.ink, textAlign: 'center' },
    lockText: { fontFamily: fonts.regular, fontSize: fontSizes.base, color: colors.muted, textAlign: 'center' },
  });
}
