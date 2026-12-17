import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { ActivityIndicator, Pressable, RefreshControl, ScrollView, StyleSheet, View } from 'react-native';
import { router } from 'expo-router';
import { SafeAreaView } from 'react-native-safe-area-context';
import Svg, { Defs, LinearGradient, Rect, Stop } from 'react-native-svg';
import { useQueryClient } from '@tanstack/react-query';
import { Avatar, ErrorState, Icon, Text, type IconName } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage } from '@/lib/errors';
import { useInvitations, useRelationship } from '@/features/social';
import { formatNumber } from '@/utils/format';
import { AvatarActionsSheet } from '../components/AvatarActionsSheet';
import { RunnerOverview } from '../components/RunnerOverview';
import { useMyProfile } from '../hooks';

/**
 * Trang cá nhân (tab Cá nhân):
 * - Đầu trang: avatar (đổi ảnh), tên, email; Tìm kiếm → Danh sách vận động viên; bánh răng → Cài đặt.
 * - Bạn bè (số bạn) → tab Bạn bè; Lời mời chạy (số lời mời đang chờ) → Lịch hẹn chạy.
 * - "Chỉnh sửa thông tin cá nhân" → Thông tin tài khoản.
 * - RunnerOverview: Thống kê / Tiến trình (Nguồn + Tuần/Tháng) và Danh sách hoạt động (dùng chung với hồ sơ bạn bè).
 */
export function ProfileScreen() {
  const { t } = useTranslation();
  const styles = useStyles();
  const { colors } = useTheme();
  const profile = useMyProfile();
  const queryClient = useQueryClient();
  const [avatarOpen, setAvatarOpen] = useState(false);
  const relationship = useRelationship(profile.data?.userId);
  const invitations = useInvitations('RECEIVED');
  const pendingInvites =
    invitations.data?.pages.flatMap((page) => page.items ?? []).filter((i) => i.status === 'PENDING').length ?? 0;

  if (profile.isError) {
    return (
      <SafeAreaView style={styles.safe} edges={['top']}>
        <ErrorState
          title={t('common.loadError')}
          message={getErrorMessage(profile.error)}
          actionLabel={t('common.retry')}
          onAction={() => void profile.refetch()}
        />
      </SafeAreaView>
    );
  }
  if (!profile.data) {
    return (
      <SafeAreaView style={styles.safe} edges={['top']}>
        <ActivityIndicator color={colors.primary} style={styles.loading} />
      </SafeAreaView>
    );
  }
  const user = profile.data;
  const refreshing = profile.isRefetching;
  const refresh = () =>
    void Promise.all([
      profile.refetch(),
      relationship.refetch(),
      invitations.refetch(),
      queryClient.invalidateQueries({ queryKey: ['run'] }),
    ]);

  return (
    <View style={styles.safe} testID="profile-screen">
      <ScrollView
        contentContainerStyle={styles.scroll}
        refreshControl={<RefreshControl refreshing={refreshing} onRefresh={refresh} />}
      >
        <SafeAreaView edges={['top']} style={styles.top}>
          <Svg style={StyleSheet.absoluteFill} preserveAspectRatio="none">
            <Defs>
              <LinearGradient id="profile-top" x1="0" y1="0" x2="0" y2="1">
                <Stop offset="0" stopColor={colors.primarySoft} />
                <Stop offset="1" stopColor={colors.paper} />
              </LinearGradient>
            </Defs>
            <Rect x={0} y={0} width="100%" height="100%" fill="url(#profile-top)" />
          </Svg>
          <View style={styles.identityRow}>
            <Pressable
              accessibilityRole="button"
              accessibilityLabel={t('profile.avatar.open')}
              onPress={() => setAvatarOpen(true)}
              testID="profile-avatar"
            >
              <View style={styles.avatarRing}>
                <Avatar uri={user.avatarUrl} name={user.displayName ?? ''} size={76} />
              </View>
            </Pressable>
            <View style={styles.identity}>
              <Text style={styles.name} numberOfLines={1}>
                {user.displayName}
              </Text>
              <Text style={styles.email} numberOfLines={1}>
                {user.email}
              </Text>
            </View>
            <HeaderButton
              icon="search"
              label={t('home.search')}
              onPress={() => router.push('/social/athletes')}
              testID="profile-search"
            />
            <HeaderButton
              icon="settings"
              label={t('profile.settings.title')}
              onPress={() => router.push('/account/settings')}
              testID="profile-settings"
            />
          </View>

          <View style={styles.counters}>
            <Counter
              value={relationship.data?.friendCount}
              label={t('profile.home.friends')}
              onPress={() => router.navigate('/(tabs)/friends')}
              testID="profile-friends"
            />
            <View style={styles.counterDivider} />
            <Counter
              value={invitations.isPending ? undefined : pendingInvites}
              label={t('profile.home.runInvites')}
              onPress={() => router.push('/social/run-dates')}
              testID="profile-run-invites"
            />
          </View>

          <Pressable
            accessibilityRole="button"
            onPress={() => router.push('/account/info')}
            style={({ pressed }) => [styles.editBtn, pressed && styles.pressed]}
            testID="profile-edit"
          >
            <Icon name="edit" size={sizes.iconSm} color={colors.ink} />
            <Text style={styles.editText}>{t('profile.home.edit')}</Text>
          </Pressable>
        </SafeAreaView>

        <View style={styles.band} />
        <RunnerOverview
          ownerName={user.displayName ?? ''}
          ownerAvatar={user.avatarUrl}
          onOpenRun={(id) => router.push({ pathname: '/run/[runId]', params: { runId: id } })}
          onSeeAll={() => router.push('/run/history')}
        />
      </ScrollView>

      {avatarOpen ? (
        <AvatarActionsSheet visible hasAvatar={Boolean(user.avatarUrl)} onClose={() => setAvatarOpen(false)} />
      ) : null}
    </View>
  );
}

function HeaderButton({
  icon,
  label,
  onPress,
  testID,
}: {
  icon: IconName;
  label: string;
  onPress: () => void;
  testID: string;
}) {
  const styles = useStyles();
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={label}
      onPress={onPress}
      style={styles.headerBtn}
      testID={testID}
    >
      <Icon name={icon} />
    </Pressable>
  );
}

function Counter({
  value,
  label,
  onPress,
  testID,
}: {
  value: number | undefined;
  label: string;
  onPress: () => void;
  testID: string;
}) {
  const styles = useStyles();
  return (
    <Pressable accessibilityRole="button" onPress={onPress} style={styles.counter} testID={testID}>
      <Text style={styles.counterValue}>{value === undefined ? '—' : formatNumber(value)}</Text>
      <Text style={styles.counterLabel}>{label}</Text>
    </Pressable>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    safe: { flex: 1, backgroundColor: colors.paper },
    loading: { marginVertical: spacing.xxl },
    pressed: { opacity: 0.85 },
    scroll: { paddingBottom: spacing.xxxl },
    top: { paddingHorizontal: spacing.screen, paddingBottom: spacing.xl, gap: spacing.lg },
    identityRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.md, paddingTop: spacing.md },
    avatarRing: {
      padding: 3,
      borderRadius: radius.pill,
      backgroundColor: colors.surface,
      borderWidth: sizes.border,
      borderColor: colors.line,
    },
    identity: { flex: 1, gap: spacing.xxs },
    name: { fontFamily: fonts.bold, fontSize: fontSizes.xxl, color: colors.ink },
    email: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    headerBtn: { width: sizes.touch, height: sizes.touch, alignItems: 'center', justifyContent: 'center' },
    counters: { flexDirection: 'row', alignItems: 'center' },
    counter: { flex: 1, gap: spacing.xxs, paddingVertical: spacing.xs },
    counterDivider: {
      width: sizes.border,
      alignSelf: 'stretch',
      backgroundColor: colors.line,
      marginRight: spacing.xl,
    },
    counterValue: { fontFamily: fonts.bold, fontSize: fontSizes.xxl, color: colors.ink },
    counterLabel: { fontFamily: fonts.regular, fontSize: fontSizes.base, color: colors.muted },
    editBtn: {
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'center',
      gap: spacing.sm,
      height: sizes.button,
      borderRadius: radius.input,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
    },
    editText: { fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.ink },
    band: { height: spacing.sm, backgroundColor: colors.chip },
  });
}
