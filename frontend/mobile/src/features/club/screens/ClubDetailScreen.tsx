import { useCallback, useMemo, useState } from 'react';
import { ActivityIndicator, Pressable, ScrollView, Share, StyleSheet, View } from 'react-native';
import { router, useFocusEffect, useLocalSearchParams } from 'expo-router';
import { setStatusBarStyle } from 'expo-status-bar';
import { launchImageLibraryAsync } from 'expo-image-picker';
import { useTranslation } from 'react-i18next';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import Svg, { Defs, LinearGradient, Rect, Stop, Text as SvgText } from 'react-native-svg';
import {
  Avatar,
  Button,
  Chip,
  Dialog,
  ErrorState,
  Icon,
  Input,
  Screen,
  Sheet,
  Text,
  toast,
  type IconName,
} from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { openConversationWith } from '@/features/social';
import { addDays, addMonths, mondayOf, vnDateString } from '@/utils/vnTime';
import { clubApi } from '../api';
import { ClubSettingsSheet, DeleteClubDialog, PostEditorSheet, RoleTag, ScheduleEditorSheet } from '../components';
import { ClubJoinButton } from '../components/ClubParts';
import { ClubActivityCard } from '../components/ClubActivityCard';
import { RankingTable, SectionCard, StatBoxes } from '../components/ClubDetailParts';
import { CoverButton, UnderlineTabs } from '../components/EventDetailParts';
import { PostCard } from '../components/EventOverview';
import { EventListCard } from '../components/EventVisuals';
import { can } from '../logic';
import {
  useClubActivities,
  useClubActivityBoard,
  useClubDetail,
  useClubEvents,
  useClubMembers,
  useClubMutation,
  useClubPosts,
  useClubSchedules,
  useClubUpload,
} from '../hooks';
import type { ClubActivity, ClubPost, ClubSchedule } from '../types';

/**
 * Trang CLB: ảnh bìa (trang trí) + nút quay lại / chia sẻ; avatar, tên, Trưởng nhóm; Chạy bộ · N thành viên ·
 * Công khai/Riêng tư. Tab:
 * - Bảng tin: số liệu tuần này (từ buổi chạy đã chia sẻ), sự kiện, bài viết.
 * - Hoạt động: buổi chạy thành viên chia sẻ lên CLB (bản đồ + số liệu).
 * - Lịch tập, Xếp hạng (tuần / tháng), Thông tin (mô tả, Trưởng nhóm, vận động viên).
 * CLB riêng tư mà chưa là thành viên: chỉ xem Thông tin. Chưa tham gia: nút "Tham gia ngay" ghim dưới đáy.
 */
type Tab = 'feed' | 'activity' | 'schedules' | 'ranking' | 'info';
const HERO_H = 200;
const PERIOD_CHOICES = 8;

export function ClubDetailScreen() {
  const { t } = useTranslation();
  const { colors, isDark } = useTheme();
  const styles = useStyles();
  const insets = useSafeAreaInsets();
  const { clubId = '' } = useLocalSearchParams<{ clubId: string }>();
  const [tab, setTab] = useState<Tab>('feed');
  const [today] = useState(() => vnDateString(Date.now()));
  const [period, setPeriod] = useState<'WEEK' | 'MONTH'>('WEEK');
  const [periodStart, setPeriodStart] = useState(() => mondayOf(vnDateString(Date.now())));
  const [periodSheet, setPeriodSheet] = useState(false);
  const [sheetPeriod, setSheetPeriod] = useState<'WEEK' | 'MONTH'>('WEEK');
  const [settings, setSettings] = useState(false);
  const [editInfo, setEditInfo] = useState(false);
  const [deleteOpen, setDeleteOpen] = useState(false);
  const [leaveOpen, setLeaveOpen] = useState(false);
  const [removing, setRemoving] = useState<ClubActivity | null>(null);
  const [postEditor, setPostEditor] = useState<ClubPost | null | false>(false);
  const [scheduleEditor, setScheduleEditor] = useState<ClubSchedule | null | false>(false);
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [visibility, setVisibility] = useState<'PUBLIC' | 'PRIVATE'>('PUBLIC');
  const [newAvatar, setNewAvatar] = useState<string | null>(null);

  const club = useClubDetail(clubId);
  const detail = club.data;
  const role = detail?.myRole;
  const isMember = detail?.myStatus === 'MEMBER';
  const locked = detail?.visibility === 'PRIVATE' && !isMember;
  const week = useClubActivityBoard(clubId, 'WEEK', today, !locked && tab === 'feed');
  const board = useClubActivityBoard(clubId, period, periodStart, !locked && tab === 'ranking');
  const activities = useClubActivities(clubId, !locked && tab === 'activity');
  const posts = useClubPosts(clubId, isMember && tab === 'feed');
  const events = useClubEvents(clubId, isMember && tab === 'feed');
  const schedules = useClubSchedules(clubId, isMember && tab === 'schedules');
  const members = useClubMembers(clubId);
  const uploadAvatar = useClubUpload('CLUB_AVATAR', clubId);
  const uploadPostImage = useClubUpload('POST_IMAGE', clubId);
  const join = useClubMutation(
    ({ id, message }: { id: string; message?: string }) => clubApi.join(id, message),
    clubId,
  );
  const cancelJoin = useClubMutation((id: string) => clubApi.cancelJoin(id), clubId);
  const leave = useClubMutation((id: string) => clubApi.leave(id), clubId);
  const removeClub = useClubMutation(({ id, confirmName }: { id: string; confirmName: string }) =>
    clubApi.deleteClub(id, confirmName),
  );
  const updateInfo = useClubMutation(
    (body: { name?: string; description?: string; visibility?: string; avatarPublicId?: string; avatarUrl?: string }) =>
      clubApi.updateClub(clubId, body),
    clubId,
  );
  type PostBody = {
    title: string;
    content: string;
    pinned?: boolean;
    imagePublicId?: string | null;
    imageUrl?: string | null;
  };
  const createPost = useClubMutation((body: PostBody) => clubApi.createPost(clubId, body), clubId);
  const updatePost = useClubMutation(
    ({ id, body }: { id: number; body: PostBody }) => clubApi.updatePost(clubId, id, body),
    clubId,
  );
  const deletePost = useClubMutation((id: number) => clubApi.deletePost(clubId, id), clubId);
  const deleteActivity = useClubMutation((id: number) => clubApi.deleteActivity(clubId, id), clubId);
  const saveSchedule = useClubMutation(
    (schedule: Partial<ClubSchedule>) =>
      schedule.id ? clubApi.updateSchedule(clubId, schedule.id, schedule) : clubApi.createSchedule(clubId, schedule),
    clubId,
  );
  const deleteSchedule = useClubMutation((id: number) => clubApi.deleteSchedule(clubId, id), clubId);

  const postRows = useMemo(
    () => (posts.data?.pages ?? []).flatMap((p) => p.items ?? []).sort((a, b) => Number(b.pinned) - Number(a.pinned)),
    [posts.data],
  );
  const eventRows = useMemo(() => (events.data?.pages ?? []).flatMap((p) => p.items ?? []).slice(0, 3), [events.data]);
  const activityRows = useMemo(() => (activities.data?.pages ?? []).flatMap((p) => p.items ?? []), [activities.data]);
  const memberRows = useMemo(
    () => (members.data?.pages ?? []).flatMap((p) => p.items ?? []).slice(0, 5),
    [members.data],
  );
  const periodLabel = (p: 'WEEK' | 'MONTH', s: string) =>
    p === 'WEEK'
      ? `${t('profile.home.week')} - ${s.slice(8, 10)}/${s.slice(5, 7)} - ${addDays(s, 6).slice(8, 10)}/${addDays(s, 6).slice(5, 7)}/${s.slice(0, 4)}`
      : `${t('profile.home.month')} - ${s.slice(5, 7)}/${s.slice(0, 4)}`;
  const choices = useMemo(() => {
    const first = sheetPeriod === 'WEEK' ? mondayOf(today) : `${today.slice(0, 7)}-01`;
    return Array.from({ length: PERIOD_CHOICES }, (_, i) =>
      sheetPeriod === 'WEEK' ? addDays(first, -7 * i) : addMonths(first, -i),
    );
  }, [sheetPeriod, today]);

  useFocusEffect(
    useCallback(() => {
      setStatusBarStyle('dark');
      return () => setStatusBarStyle(isDark ? 'light' : 'dark');
    }, [isDark]),
  );

  const submitClubInfo = async () => {
    try {
      const media = newAvatar ? await uploadAvatar.mutateAsync(newAvatar) : undefined;
      await updateInfo.mutateAsync({
        name: name.trim(),
        description: description.trim(),
        visibility,
        ...(media ? { avatarPublicId: media.publicId, avatarUrl: media.secureUrl } : {}),
      });
      setNewAvatar(null);
      setEditInfo(false);
    } catch (error) {
      toast.error(
        isApiError(error) && error.code === 5030 ? t('club.settings.nothingChanged') : getErrorMessage(error),
      );
    }
  };
  const savePost = async (data: {
    id?: number;
    title: string;
    content: string;
    pinned: boolean;
    image?: { uri: string };
  }) => {
    try {
      const media = data.image ? await uploadPostImage.mutateAsync(data.image.uri) : undefined;
      const body = {
        title: data.title,
        content: data.content,
        pinned: data.pinned,
        imagePublicId: media?.publicId ?? null,
        imageUrl: media?.secureUrl ?? null,
      };
      if (data.id) await updatePost.mutateAsync({ id: data.id, body });
      else await createPost.mutateAsync(body);
      setPostEditor(false);
    } catch (error) {
      toast.error(getErrorMessage(error));
    }
  };
  const goToMembers = () => router.push({ pathname: '/(tabs)/clubs/members/[clubId]', params: { clubId } });
  const openEditInfo = () => {
    setName(detail?.name ?? '');
    setDescription(detail?.description ?? '');
    setVisibility(detail?.visibility ?? 'PUBLIC');
    setSettings(false);
    setEditInfo(true);
  };

  if (club.isPending)
    return (
      <Screen>
        <ActivityIndicator color={colors.primary} />
      </Screen>
    );
  if (club.isError && !(isApiError(club.error) && club.error.code === 5003))
    return (
      <Screen>
        <ErrorState
          title={t('club.loadError')}
          message={getErrorMessage(club.error)}
          actionLabel={t('common.retry')}
          onAction={() => void club.refetch()}
        />
      </Screen>
    );
  if (!detail)
    return (
      <Screen>
        <ErrorState
          title={t('club.notFound')}
          message={getErrorMessage(club.error)}
          secondaryLabel={t('common.back')}
          onSecondary={() => router.back()}
        />
      </Screen>
    );

  const tabs = [
    { key: 'feed' as const, label: t('club.page.tabFeed') },
    { key: 'activity' as const, label: t('club.page.tabActivity') },
    { key: 'schedules' as const, label: t('club.page.tabSchedules') },
    { key: 'ranking' as const, label: t('club.page.tabRanking') },
    { key: 'info' as const, label: t('club.page.tabInfo') },
  ];
  const lockedView = (
    <SectionCard>
      <View style={styles.lockedBox}>
        <Icon name="lock" size={32} color={colors.muted} />
        <Text style={styles.lockedText}>{t('club.joinToView')}</Text>
      </View>
    </SectionCard>
  );
  const infoRows: { icon: IconName; label: string }[] = [
    { icon: 'run', label: t('club.list.sport') },
    { icon: 'friends', label: t('club.memberCount', { count: detail.memberCount ?? 0 }) },
    {
      icon: detail.visibility === 'PUBLIC' ? 'globe' : 'lock',
      label: t(detail.visibility === 'PUBLIC' ? 'club.public' : 'club.private'),
    },
  ];

  let body: React.ReactNode;
  if (tab === 'info') {
    body = (
      <>
        <SectionCard title={t('club.page.description')}>
          <Text style={styles.description}>{detail.description}</Text>
        </SectionCard>
        {detail.leader ? (
          <SectionCard title={t('club.page.management')}>
            <View style={styles.personRow}>
              <Avatar name={detail.leader.displayName} uri={detail.leader.avatarUrl} size={sizes.avatar + spacing.xs} />
              <View style={styles.flex}>
                <Text style={styles.personName}>{detail.leader.displayName}</Text>
                <Text style={styles.muted}>{t('club.labels.role.leader')}</Text>
              </View>
            </View>
            <Button
              title={t('club.page.contact')}
              variant="secondary"
              onPress={() =>
                detail.leader?.userId &&
                void openConversationWith(detail.leader.userId).catch((e) => toast.error(getErrorMessage(e)))
              }
              testID="club-contact-leader"
            />
          </SectionCard>
        ) : null}
        {!locked ? (
          <SectionCard
            title={t('club.page.athletes', { count: detail.memberCount ?? 0 })}
            action={t('home.seeAll')}
            onAction={goToMembers}
            testID="club-members-card"
          >
            {memberRows.map((m, i) => (
              <View key={m.memberId} style={styles.memberRow}>
                <Text style={styles.memberIndex}>{i + 1}</Text>
                <Avatar name={m.user.displayName} uri={m.user.avatarUrl} size={sizes.avatar} />
                <Text style={[styles.personName, styles.flex]} numberOfLines={1}>
                  {m.user.displayName}
                </Text>
                <RoleTag role={m.role} />
              </View>
            ))}
          </SectionCard>
        ) : null}
        {role && role !== 'LEADER' && isMember ? (
          <Button
            title={t('club.leave')}
            variant="danger-outline"
            onPress={() => setLeaveOpen(true)}
            testID="club-leave"
          />
        ) : null}
      </>
    );
  } else if (locked) {
    body = lockedView;
  } else if (tab === 'feed') {
    body = (
      <>
        <SectionCard title={t('club.page.thisWeek')}>
          {week.isPending ? (
            <ActivityIndicator color={colors.primary} />
          ) : (
            <StatBoxes board={week.data} testID="club-week-stats" />
          )}
        </SectionCard>
        {isMember ? (
          <>
            <SectionCard title={t('club.page.events')} testID="club-feed-events">
              {can(role, 'CREATE_EVENT') ? (
                <Button
                  title={t('club.event.createTitle')}
                  variant="secondary"
                  onPress={() => router.push({ pathname: '/(tabs)/clubs/events/new', params: { clubId } })}
                  testID="club-event-create"
                />
              ) : null}
              {events.isPending ? (
                <ActivityIndicator color={colors.primary} />
              ) : eventRows.length === 0 ? (
                <Text style={styles.emptyText}>{t('club.detail.empty.events')}</Text>
              ) : (
                eventRows.map((e) => (
                  <EventListCard
                    key={e.id}
                    event={e}
                    onPress={() =>
                      router.push({ pathname: '/(tabs)/clubs/events/[eventId]', params: { eventId: e.id, clubId } })
                    }
                  />
                ))
              )}
            </SectionCard>
            {can(role, 'MANAGE_POSTS') ? (
              <Button
                title={t('club.detail.writePost')}
                onPress={() => setPostEditor(null)}
                testID="post-create-open"
              />
            ) : null}
            {posts.isPending ? (
              <ActivityIndicator color={colors.primary} />
            ) : postRows.length === 0 ? (
              <SectionCard>
                <Text style={styles.emptyText}>{t('club.detail.empty.posts')}</Text>
              </SectionCard>
            ) : (
              postRows.map((post) => (
                <View key={post.id}>
                  <PostCard post={post} />
                  {can(role, 'MANAGE_POSTS') ? (
                    <View style={styles.postActions}>
                      <Pressable onPress={() => setPostEditor(post)} hitSlop={8}>
                        <Text style={styles.link}>{t('common.edit')}</Text>
                      </Pressable>
                      <Pressable
                        onPress={() => deletePost.mutate(post.id, { onError: (e) => toast.error(getErrorMessage(e)) })}
                        hitSlop={8}
                      >
                        <Text style={styles.dangerLink}>{t('common.delete')}</Text>
                      </Pressable>
                    </View>
                  ) : null}
                </View>
              ))
            )}
          </>
        ) : null}
      </>
    );
  } else if (tab === 'activity') {
    body = activities.isPending ? (
      <ActivityIndicator color={colors.primary} />
    ) : activityRows.length === 0 ? (
      <SectionCard>
        <Text style={styles.emptyText}>{t('club.activity.empty')}</Text>
      </SectionCard>
    ) : (
      <View style={styles.bleed}>
        {activityRows.map((a) => (
          <ClubActivityCard key={a.id} activity={a} onDelete={setRemoving} />
        ))}
        {activities.hasNextPage ? (
          <Button
            title={t('club.detail.morePosts')}
            variant="secondary"
            loading={activities.isFetchingNextPage}
            onPress={() => void activities.fetchNextPage()}
            style={styles.more}
          />
        ) : null}
      </View>
    );
  } else if (tab === 'schedules') {
    body = !isMember ? (
      lockedView
    ) : (
      <>
        {can(role, 'MANAGE_SCHEDULES') ? (
          <Button
            title={t('club.schedules.create')}
            onPress={() => setScheduleEditor(null)}
            testID="schedule-create-open"
          />
        ) : null}
        {schedules.isPending ? (
          <ActivityIndicator color={colors.primary} />
        ) : (schedules.data ?? []).length === 0 ? (
          <SectionCard>
            <Text style={styles.emptyText}>{t('club.detail.empty.schedules')}</Text>
          </SectionCard>
        ) : (
          (schedules.data ?? []).map((item) => (
            <SectionCard key={item.id}>
              <View style={styles.scheduleRow}>
                <View style={styles.scheduleDay}>
                  <Text style={styles.scheduleDayText}>{t(`club.weekday.${item.dayOfWeek}`)}</Text>
                </View>
                <View style={styles.flex}>
                  <Text style={styles.personName}>{item.title}</Text>
                  <Text style={styles.muted}>
                    {item.startTime} · {item.durationMinutes} {t('club.schedules.minutes')}
                  </Text>
                  <Text style={styles.muted}>
                    {item.locationName}
                    {item.note ? ` · ${item.note}` : ''}
                  </Text>
                </View>
              </View>
              {can(role, 'MANAGE_SCHEDULES') ? (
                <View style={styles.postActions}>
                  <Pressable onPress={() => setScheduleEditor(item)} hitSlop={8}>
                    <Text style={styles.link}>{t('common.edit')}</Text>
                  </Pressable>
                  <Pressable
                    onPress={() => deleteSchedule.mutate(item.id, { onError: (e) => toast.error(getErrorMessage(e)) })}
                    hitSlop={8}
                  >
                    <Text style={styles.dangerLink}>{t('common.delete')}</Text>
                  </Pressable>
                </View>
              ) : null}
            </SectionCard>
          ))
        )}
      </>
    );
  } else {
    body = (
      <>
        <Pressable
          accessibilityRole="button"
          onPress={() => {
            setSheetPeriod(period);
            setPeriodSheet(true);
          }}
          style={styles.periodPill}
          testID="club-ranking-period"
        >
          <Text style={styles.periodText} numberOfLines={1}>
            {periodLabel(period, periodStart)}
          </Text>
          <Icon name="chevronDown" size={sizes.iconSm} color={colors.muted} />
        </Pressable>
        {board.isPending ? (
          <ActivityIndicator color={colors.primary} />
        ) : board.data ? (
          <>
            <StatBoxes board={board.data} testID="club-ranking-stats" />
            <SectionCard title={t('club.page.leaderboard')}>
              <RankingTable board={board.data} />
            </SectionCard>
          </>
        ) : (
          <ErrorState
            title={t('club.loadError')}
            message={getErrorMessage(board.error)}
            actionLabel={t('common.retry')}
            onAction={() => void board.refetch()}
          />
        )}
      </>
    );
  }

  return (
    <View style={styles.root} testID="club-detail-screen">
      <ScrollView contentContainerStyle={[styles.scroll, !isMember && styles.scrollWithFooter]}>
        <View style={styles.hero}>
          <Svg width="100%" height="100%" viewBox="0 0 400 200" preserveAspectRatio="xMidYMid slice">
            <Defs>
              <LinearGradient id="club-hero" x1="0" y1="0" x2="1" y2="1">
                <Stop offset="0" stopColor={colors.primarySoft} />
                <Stop offset="1" stopColor={colors.surface} />
              </LinearGradient>
            </Defs>
            <Rect x={0} y={0} width={400} height={200} fill="url(#club-hero)" />
            <SvgText
              x={200}
              y={140}
              textAnchor="middle"
              fontFamily={fonts.number}
              fontSize={120}
              fill={colors.primary}
              opacity={0.08}
            >
              VataS
            </SvgText>
          </Svg>
        </View>
        <View style={[styles.heroBar, { top: insets.top + spacing.sm }]}>
          <CoverButton icon="back" label={t('common.back')} onPress={() => router.back()} testID="club-back" />
          <View style={styles.heroRight}>
            {can(role, 'MANAGE_POSTS') ? (
              <CoverButton
                icon="settings"
                label={t('club.settings.title')}
                onPress={() => setSettings(true)}
                testID="club-settings-open"
              />
            ) : null}
            <CoverButton
              icon="share"
              label={t('club.detail.share')}
              onPress={() => void Share.share({ message: t('club.page.shareMessage', { name: detail.name }) })}
              testID="club-share"
            />
          </View>
        </View>
        <View style={styles.sheet}>
          <View style={styles.identity}>
            <Avatar uri={detail.avatarUrl} name={detail.name} size={76} variant="initials" />
            <View style={styles.flex}>
              <Text style={styles.name} numberOfLines={2} accessibilityRole="header">
                {detail.name}
              </Text>
              {detail.leader ? (
                <Text style={styles.muted} numberOfLines={1}>
                  {t('club.page.leader', { name: detail.leader.displayName })}
                </Text>
              ) : null}
              {role ? (
                <View style={styles.roleTag}>
                  <RoleTag role={role} />
                </View>
              ) : null}
            </View>
          </View>
          <View style={styles.infoRows}>
            {infoRows.map((r) => (
              <View key={r.label} style={styles.infoItem}>
                <Icon name={r.icon} size={sizes.iconSm} color={colors.ink2} />
                <Text style={styles.infoText}>{r.label}</Text>
              </View>
            ))}
          </View>
        </View>
        <View style={styles.tabsWrap}>
          <UnderlineTabs tabs={tabs} value={tab} onChange={setTab} testIDPrefix="club-detail-tab" />
        </View>
        <View style={styles.body}>{body}</View>
      </ScrollView>
      {!isMember ? (
        <View style={[styles.footer, { paddingBottom: insets.bottom + spacing.md }]}>
          <ClubJoinButton
            club={detail}
            onJoin={(id, message) => join.mutateAsync({ id, message })}
            onCancelJoin={(id) => cancelJoin.mutateAsync(id)}
            onOpenClub={() => undefined}
          />
        </View>
      ) : null}

      <Sheet visible={periodSheet} onClose={() => setPeriodSheet(false)} title={t('profile.home.choosePeriod')}>
        <View style={styles.sheetTabs}>
          {(['WEEK', 'MONTH'] as const).map((p) => (
            <Chip
              key={p}
              label={p === 'WEEK' ? t('profile.home.byWeek') : t('profile.home.byMonth')}
              selected={sheetPeriod === p}
              onPress={() => setSheetPeriod(p)}
            />
          ))}
        </View>
        {choices.map((s, i) => {
          const selected = sheetPeriod === period && s === periodStart;
          return (
            <Pressable
              key={s}
              accessibilityRole="button"
              onPress={() => {
                setPeriod(sheetPeriod);
                setPeriodStart(s);
                setPeriodSheet(false);
              }}
              style={[styles.option, selected && styles.optionOn]}
              testID={`club-period-choice-${i}`}
            >
              <Text style={[styles.optionText, selected && styles.optionTextOn]}>{periodLabel(sheetPeriod, s)}</Text>
              {selected ? <Icon name="check" size={sizes.iconSm} color={colors.primary} /> : null}
            </Pressable>
          );
        })}
      </Sheet>
      <Dialog
        visible={removing !== null}
        title={t('club.activity.removeTitle')}
        message={t('club.activity.removeMessage')}
        confirmLabel={t('club.activity.remove')}
        confirmVariant="danger-outline"
        cancelLabel={t('common.cancel')}
        onCancel={() => setRemoving(null)}
        onConfirm={() => {
          if (removing) deleteActivity.mutate(removing.id, { onError: (e) => toast.error(getErrorMessage(e)) });
          setRemoving(null);
        }}
        testID="club-activity-remove-dialog"
      />
      <ClubSettingsSheet
        visible={settings}
        role={role}
        onClose={() => setSettings(false)}
        onEdit={openEditInfo}
        onPosts={() => {
          setSettings(false);
          setTab('feed');
        }}
        onSchedules={() => {
          setSettings(false);
          setTab('schedules');
        }}
        onMembers={() => {
          setSettings(false);
          goToMembers();
        }}
        onDelete={() => {
          setSettings(false);
          setDeleteOpen(true);
        }}
      />
      <Sheet
        visible={editInfo}
        onClose={() => setEditInfo(false)}
        title={t('club.settings.editInfo')}
        testID="club-edit-info-sheet"
      >
        <Button
          title={t('club.create.chooseAvatar')}
          variant="secondary"
          onPress={async () => {
            const result = await launchImageLibraryAsync({
              mediaTypes: ['images'],
              allowsEditing: true,
              aspect: [1, 1],
              quality: 0.82,
            });
            if (!result.canceled && result.assets[0]) setNewAvatar(result.assets[0].uri);
          }}
          testID="club-edit-avatar-pick"
        />
        <Input label={t('club.create.name')} value={name} onChangeText={setName} maxLength={100} />
        <Input
          label={t('club.create.description')}
          value={description}
          onChangeText={setDescription}
          multiline
          maxLength={1000}
        />
        <View style={styles.sheetTabs}>
          <Chip label={t('club.public')} selected={visibility === 'PUBLIC'} onPress={() => setVisibility('PUBLIC')} />
          <Chip
            label={t('club.private')}
            selected={visibility === 'PRIVATE'}
            onPress={() => setVisibility('PRIVATE')}
          />
        </View>
        <Button
          title={t('common.save')}
          loading={updateInfo.isPending || uploadAvatar.isPending}
          onPress={() => void submitClubInfo()}
          testID="club-edit-save"
        />
      </Sheet>
      <DeleteClubDialog
        key={`${deleteOpen}-${detail.name}`}
        visible={deleteOpen}
        clubName={detail.name}
        loading={removeClub.isPending}
        onClose={() => setDeleteOpen(false)}
        onDelete={(confirmName) =>
          removeClub.mutate(
            { id: clubId, confirmName },
            { onSuccess: () => router.replace('/(tabs)/clubs'), onError: (e) => toast.error(getErrorMessage(e)) },
          )
        }
      />
      <Dialog
        visible={leaveOpen}
        title={t('club.leaveTitle')}
        message={t('club.leaveMessage')}
        confirmLabel={t('club.leave')}
        cancelLabel={t('common.cancel')}
        onCancel={() => setLeaveOpen(false)}
        onConfirm={() =>
          leave.mutate(clubId, {
            onSuccess: () => router.replace('/(tabs)/clubs'),
            onError: (e) =>
              toast.error(isApiError(e) && e.code === 5015 ? t('club.leaderCannotLeave') : getErrorMessage(e)),
          })
        }
        testID="club-leave-dialog"
      />
      <PostEditorSheet
        key={postEditor === false ? 'post-closed' : `post-${postEditor?.id ?? 'new'}`}
        visible={postEditor !== false}
        post={postEditor || null}
        loading={uploadPostImage.isPending || createPost.isPending || updatePost.isPending}
        onClose={() => setPostEditor(false)}
        onSave={(data) => void savePost(data)}
      />
      <ScheduleEditorSheet
        key={scheduleEditor === false ? 'schedule-closed' : `schedule-${scheduleEditor?.id ?? 'new'}`}
        visible={scheduleEditor !== false}
        schedule={scheduleEditor || null}
        loading={saveSchedule.isPending}
        onClose={() => setScheduleEditor(false)}
        onSave={(data) =>
          saveSchedule.mutate(data, {
            onSuccess: () => setScheduleEditor(false),
            onError: (e) =>
              toast.error(isApiError(e) && e.code === 5045 ? t('club.schedules.limit') : getErrorMessage(e)),
          })
        }
      />
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    root: { flex: 1, backgroundColor: colors.chip },
    flex: { flex: 1 },
    scroll: { paddingBottom: spacing.xxxl },
    scrollWithFooter: { paddingBottom: 120 },
    hero: { height: HERO_H },
    heroBar: {
      position: 'absolute',
      left: spacing.screen,
      right: spacing.screen,
      flexDirection: 'row',
      justifyContent: 'space-between',
    },
    heroRight: { flexDirection: 'row', gap: spacing.sm },
    sheet: {
      marginTop: -radius.sheet,
      borderTopLeftRadius: radius.sheet,
      borderTopRightRadius: radius.sheet,
      backgroundColor: colors.paper,
      padding: spacing.screen,
      gap: spacing.lg,
    },
    identity: { flexDirection: 'row', alignItems: 'center', gap: spacing.lg },
    name: { fontFamily: fonts.bold, fontSize: fontSizes.h2, lineHeight: fontSizes.h2 * 1.25, color: colors.ink },
    muted: { fontFamily: fonts.regular, fontSize: fontSizes.base, color: colors.muted },
    roleTag: { flexDirection: 'row', marginTop: spacing.xs },
    infoRows: { flexDirection: 'row', flexWrap: 'wrap', columnGap: spacing.xl, rowGap: spacing.sm },
    infoItem: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    infoText: { fontFamily: fonts.regular, fontSize: fontSizes.md, color: colors.ink },
    tabsWrap: { backgroundColor: colors.paper },
    body: { padding: spacing.screen, gap: spacing.md },
    bleed: { marginHorizontal: -spacing.screen },
    more: { marginHorizontal: spacing.screen },
    description: {
      fontFamily: fonts.regular,
      fontSize: fontSizes.md,
      lineHeight: fontSizes.md * 1.55,
      color: colors.ink2,
    },
    personRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    personName: { fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.ink },
    memberRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    memberIndex: { width: 18, fontFamily: fonts.regular, fontSize: fontSizes.md, color: colors.muted },
    lockedBox: { alignItems: 'center', gap: spacing.md, paddingVertical: spacing.xl },
    lockedText: { fontFamily: fonts.medium, fontSize: fontSizes.md, color: colors.muted, textAlign: 'center' },
    emptyText: { fontFamily: fonts.regular, fontSize: fontSizes.md, color: colors.muted, textAlign: 'center' },
    postActions: { flexDirection: 'row', gap: spacing.xl, paddingHorizontal: spacing.lg, paddingTop: spacing.sm },
    link: { fontFamily: fonts.semibold, fontSize: fontSizes.sm, color: colors.primary },
    dangerLink: { fontFamily: fonts.semibold, fontSize: fontSizes.sm, color: colors.dangerText },
    scheduleRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    scheduleDay: {
      width: 56,
      height: 56,
      borderRadius: radius.card,
      backgroundColor: colors.primarySoft,
      alignItems: 'center',
      justifyContent: 'center',
    },
    scheduleDayText: { fontFamily: fonts.bold, fontSize: fontSizes.sm, color: colors.primary, textAlign: 'center' },
    periodPill: {
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'space-between',
      gap: spacing.sm,
      height: 42,
      paddingHorizontal: spacing.lg,
      borderRadius: radius.pill,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
    },
    periodText: { flex: 1, fontFamily: fonts.regular, fontSize: fontSizes.base, color: colors.ink },
    footer: {
      position: 'absolute',
      left: 0,
      right: 0,
      bottom: 0,
      paddingHorizontal: spacing.screen,
      paddingTop: spacing.md,
      backgroundColor: colors.paper,
      borderTopLeftRadius: radius.sheet,
      borderTopRightRadius: radius.sheet,
    },
    sheetTabs: { flexDirection: 'row', gap: spacing.sm, marginBottom: spacing.sm },
    option: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      minHeight: 46,
      paddingHorizontal: spacing.lg,
      borderRadius: radius.input,
    },
    optionOn: { backgroundColor: colors.primarySoft },
    optionText: { flex: 1, fontFamily: fonts.regular, fontSize: fontSizes.md, color: colors.ink },
    optionTextOn: { fontFamily: fonts.semibold, color: colors.primary },
  });
}
