import { useCallback, useMemo, useState } from 'react';
import { ActivityIndicator, ScrollView, Share, StyleSheet, View } from 'react-native';
import { Redirect, router, useFocusEffect, useLocalSearchParams } from 'expo-router';
import { setStatusBarStyle } from 'expo-status-bar';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useTranslation } from 'react-i18next';
import { MapBase, TrackLayer, bboxOf, type LatLng } from '@/components/map';
import { Button, Dialog, ErrorState, Input, Screen, Sheet, Tag, Text, toast } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { formatNumber } from '@/utils/format';
import { vnDateTime, vnDayMonthYear, vnHourMinute } from '@/utils/vnTime';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { useSession } from '@/stores/session';
import { EventStatusTag, MyEventRunsSheet } from '../components/ClubParts';
import { PostEditorSheet } from '../components/ManagementSheets';
import { ExpandableText, OrganizerCard, OverviewCard, ParticipantsCard, PostCard } from '../components/EventOverview';
import {
  CoverButton,
  InfoRow,
  RankList,
  StatGrid,
  UnderlineTabs,
  type EventStat,
} from '../components/EventDetailParts';
import { EventCover, EventPhasePill } from '../components/EventVisuals';
import { clubApi } from '../api';
import { can, formatDuration } from '../logic';
import {
  useClubDetail,
  useClubEvent,
  useClubMutation,
  useClubPosts,
  useClubUpload,
  useEventLeaderboard,
  useFlaggedRuns,
  useMyEventRuns,
  useRunTrack,
  useCurrentTimestamp,
} from '../hooks';
import type { FlaggedEventRun } from '../types';
import { useTheme } from '@/hooks/useTheme';

type Tab = 'leaderboard' | 'flagged' | 'about' | 'posts';
const parseTrack = (raw: unknown): LatLng[] => {
  const outer = raw as { geometry?: { coordinates?: unknown }; coordinates?: unknown } | null;
  const coordinates = outer?.geometry?.coordinates ?? outer?.coordinates;
  if (!Array.isArray(coordinates)) return [];
  return coordinates.flatMap((point) =>
    Array.isArray(point) && point.length >= 2 && Number.isFinite(Number(point[0])) && Number.isFinite(Number(point[1]))
      ? [{ lng: Number(point[0]), lat: Number(point[1]) }]
      : [],
  );
};

export function EventDetailScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const insets = useSafeAreaInsets();
  const { isDark } = useTheme();
  const { eventId = '', clubId = '' } = useLocalSearchParams<{ eventId: string; clubId: string }>();
  const userId = useSession((s) => s.account?.id);
  const now = useCurrentTimestamp();
  const [tab, setTab] = useState<Tab>('leaderboard');
  const [runsOpen, setRunsOpen] = useState(false);
  // Cuộn qua ảnh bìa: hiện nền đặc sau thanh trạng thái để chữ không chạy dưới giờ / pin
  const [pastHero, setPastHero] = useState(false);
  const [leaveOpen, setLeaveOpen] = useState(false);
  const [finishOpen, setFinishOpen] = useState(false);
  const [writing, setWriting] = useState(false);
  const [action, setAction] = useState<'reject' | 'cancel' | 'disqualify' | null>(null);
  const [reason, setReason] = useState('');
  const [selectedRun, setSelectedRun] = useState<FlaggedEventRun | null>(null);
  const [reviewSheet, setReviewSheet] = useState(false);
  const club = useClubDetail(clubId);
  const eventQuery = useClubEvent(clubId, eventId);
  const event = eventQuery.data;
  const role = club.data?.myRole;
  const board = useEventLeaderboard(clubId, eventId);
  const myRuns = useMyEventRuns(clubId, eventId, runsOpen);
  const flagged = useFlaggedRuns(clubId, eventId, tab === 'flagged' && can(role, 'REVIEW_FLAGGED_RUN'));
  const track = useRunTrack(clubId, eventId, reviewSheet ? (selectedRun?.runId ?? null) : null);
  const join = useClubMutation(() => clubApi.joinEvent(clubId, eventId), clubId);
  const leave = useClubMutation(() => clubApi.leaveEvent(clubId, eventId), clubId);
  const finish = useClubMutation(() => clubApi.finishEvent(clubId, eventId), clubId);
  const togglePause = useClubMutation(
    (pause: boolean) => (pause ? clubApi.pauseEvent(clubId, eventId) : clubApi.resumeEvent(clubId, eventId)),
    clubId,
  );
  const posts = useClubPosts(clubId, tab === 'posts');
  const uploadPostImage = useClubUpload('POST_IMAGE', clubId);
  const createPost = useClubMutation(
    (body: {
      title: string;
      content: string;
      pinned?: boolean;
      imagePublicId?: string | null;
      imageUrl?: string | null;
    }) => clubApi.createPost(clubId, body),
    clubId,
  );
  const reviewEvent = useClubMutation(
    ({ next, note }: { next: 'APPROVE' | 'REJECT'; note?: string }) =>
      clubApi.approveEvent(clubId, eventId, next, note),
    clubId,
  );
  const cancelEvent = useClubMutation((note: string) => clubApi.cancelEvent(clubId, eventId, note), clubId);
  const reviewRun = useClubMutation(
    ({ runId, decision, note }: { runId: string; decision: 'ACCEPT' | 'DISQUALIFY'; note?: string }) =>
      clubApi.reviewRun(clubId, eventId, runId, decision, note),
    clubId,
  );
  const runRows = flagged.data ?? [];
  // Chữ thanh trạng thái trắng trên ảnh bìa; rời màn thì trả lại theo giao diện sáng/tối
  useFocusEffect(
    useCallback(() => {
      setStatusBarStyle('light');
      return () => setStatusBarStyle(isDark ? 'light' : 'dark');
    }, [isDark]),
  );
  const coordinates = useMemo(() => parseTrack(track.data), [track.data]);
  const isLeader = role === 'LEADER';
  const postRows = useMemo(
    () =>
      (posts.data?.pages ?? []).flatMap((page) => page.items ?? []).sort((a, b) => Number(b.pinned) - Number(a.pinned)),
    [posts.data],
  );
  const savePost = async (data: { title: string; content: string; pinned: boolean; image?: { uri: string } }) => {
    try {
      const media = data.image ? await uploadPostImage.mutateAsync(data.image.uri) : undefined;
      await createPost.mutateAsync({
        title: data.title,
        content: data.content,
        pinned: data.pinned,
        imagePublicId: media?.publicId ?? null,
        imageUrl: media?.secureUrl ?? null,
      });
      setWriting(false);
      toast.show(t('club.detail.postCreated'));
    } catch (error) {
      toast.error(getErrorMessage(error));
    }
  };
  // Người ngoài xem sự kiện của CLB công khai: không có vai trò, phải tham gia CLB trước
  const isMember = !!role;
  const isCreator = event?.creator?.userId === userId;
  // Leader: mọi sự kiện; Collaborator: sự kiện do mình tạo (chờ duyệt, hoặc đã đăng chưa kết thúc)
  const managesEvent = isLeader || (role === 'COLLABORATOR' && isCreator);
  const canCancel =
    !!event &&
    managesEvent &&
    (event.status === 'PENDING_APPROVAL' || (event.status === 'PUBLISHED' && event.phase !== 'ENDED'));
  // Tạm dừng / tiếp tục: sự kiện đã đăng chưa kết thúc
  const canPause = !!event && managesEvent && event.status === 'PUBLISHED' && event.phase !== 'ENDED';
  const paused = !!event?.pausedAt;
  const onTogglePause = () =>
    togglePause.mutate(!paused, {
      onSuccess: () => toast.show(t(paused ? 'club.event.resumed' : 'club.event.paused')),
      onError: (error) =>
        toast.error(
          isApiError(error) && (error.code === 5055 || error.code === 5056)
            ? t('club.event.pauseUnavailable')
            : getErrorMessage(error),
        ),
    });
  // Kết thúc sớm: chỉ Leader, sự kiện đã đăng đang diễn ra
  const canFinish = isLeader && event?.status === 'PUBLISHED' && event.phase === 'ONGOING';
  const canEdit =
    !!event && event.status === 'PENDING_APPROVAL' && (isLeader || (role === 'COLLABORATOR' && isCreator));
  const submitAction = async () => {
    const trimmed = reason.trim();
    if (trimmed.length < 5) return;
    try {
      if (action === 'reject') await reviewEvent.mutateAsync({ next: 'REJECT', note: trimmed });
      if (action === 'cancel') await cancelEvent.mutateAsync(trimmed);
      if (action === 'disqualify' && selectedRun)
        await reviewRun.mutateAsync({ runId: selectedRun.runId, decision: 'DISQUALIFY', note: trimmed });
      setReason('');
      setAction(null);
      setReviewSheet(false);
    } catch (error) {
      toast.error(
        isApiError(error) && error.code === 5032
          ? t('club.event.notPending')
          : isApiError(error) && error.code === 5039
            ? t('club.event.notCancellable')
            : isApiError(error) && error.code === 5048
              ? t('club.event.runGone')
              : getErrorMessage(error),
      );
    }
  };

  // Thiếu clubId (vd. mở từ thông báo chỉ có eventId) thì query bị tắt và isPending mãi → báo không tìm thấy
  // thay vì xoay vòng vô hạn. Backend chưa có GET sự kiện theo eventId riêng.
  if (!clubId || !eventId)
    return (
      <Screen>
        <ErrorState
          title={t('club.event.notFound')}
          secondaryLabel={t('common.back')}
          onSecondary={() => router.back()}
        />
      </Screen>
    );
  if (eventQuery.isPending || club.isPending)
    return (
      <Screen>
        <ActivityIndicator color={colors.primary} />
      </Screen>
    );
  // CLB riêng tư mà mình chưa là thành viên (5003 NOT_CLUB_MEMBER): sang trang CLB để xin tham gia
  if (eventQuery.isError && isApiError(eventQuery.error) && eventQuery.error.code === 5003)
    return <Redirect href={{ pathname: '/(tabs)/clubs/[clubId]', params: { clubId } }} />;
  if (eventQuery.isError)
    return (
      <Screen>
        <ErrorState
          title={t('club.event.loadError')}
          message={getErrorMessage(eventQuery.error)}
          actionLabel={t('common.retry')}
          onAction={() => void eventQuery.refetch()}
        />
      </Screen>
    );
  if (!event)
    return (
      <Screen>
        <ErrorState
          title={t('club.event.notFound')}
          secondaryLabel={t('common.back')}
          onSecondary={() => router.back()}
        />
      </Screen>
    );
  const showJoin =
    event.status === 'PUBLISHED' && !event.pausedAt && !event.joined && now < new Date(event.endAt).getTime();
  const distanceType = event.type === 'DISTANCE_CHALLENGE';
  const me = board.data?.me;
  // Khoảng trắng không ngắt dòng: ngày và giờ luôn cùng một dòng
  const when = (iso: string) => `${vnDayMonthYear(iso)}\u00A0-\u00A0${vnHourMinute(iso)}`;
  const tabs = [
    { key: 'about' as const, label: t('club.detail.overview') },
    { key: 'leaderboard' as const, label: t('club.detail.leaderboard') },
    { key: 'posts' as const, label: t('club.detail.clubPosts') },
    ...(can(role, 'REVIEW_FLAGGED_RUN') ? [{ key: 'flagged' as const, label: t('club.event.tab.flagged') }] : []),
  ];
  const stats: EventStat[] = [
    {
      icon: 'friends',
      value: event.maxParticipants
        ? `${formatNumber(event.participantCount)}/${formatNumber(event.maxParticipants)}`
        : formatNumber(event.participantCount),
      label: t('club.detail.statParticipants'),
      testID: 'event-stat-participants',
    },
    {
      icon: 'medal',
      value: me?.rank ? `#${me.rank}` : '—',
      label: t('club.detail.statMyRank'),
      testID: 'event-stat-rank',
    },
    {
      icon: 'run',
      value: me
        ? distanceType
          ? `${formatNumber((me.totalDistanceMeters ?? 0) / 1000, 1)} km`
          : formatDuration(me.bestTimeSeconds)
        : '—',
      label: distanceType ? t('club.detail.statMyDistance') : t('club.detail.statMyBest'),
      testID: 'event-stat-mine',
    },
    {
      icon: 'clipboard',
      value: me ? formatNumber(me.runCount) : '—',
      label: t('club.detail.statMyRuns'),
      testID: 'event-stat-runs',
    },
  ];
  const share = () =>
    void Share.share({
      message: t('club.detail.shareMessage', {
        name: event.name,
        club: event.clubName,
        from: when(event.startAt),
        to: when(event.endAt),
      }),
    });

  // Nút chính ghim dưới đáy: tham gia (hoặc vào CLB trước), đã tham gia thì xem lịch sử tích lũy
  const footer = showJoin ? (
    isMember ? (
      <Button
        title={t('club.event.join')}
        size="lg"
        loading={join.isPending}
        onPress={() =>
          join.mutate(undefined, {
            onError: (error) =>
              toast.error(
                isApiError(error) && error.code === 5037
                  ? t('club.event.full')
                  : isApiError(error) && error.code === 5038
                    ? t('club.event.alreadyStarted')
                    : getErrorMessage(error),
              ),
          })
        }
        testID="event-join"
      />
    ) : (
      <Button
        title={t('club.event.joinClubFirst')}
        size="lg"
        onPress={() => router.push({ pathname: '/(tabs)/clubs/[clubId]', params: { clubId } })}
        testID="event-join-club"
      />
    )
  ) : event.joined ? (
    <Button
      title={t('club.event.myRuns')}
      size="lg"
      variant="secondary"
      onPress={() => setRunsOpen(true)}
      testID="event-my-runs"
    />
  ) : null;

  return (
    <View style={styles.root} testID="event-detail-screen">
      <ScrollView
        contentContainerStyle={styles.scroll}
        showsVerticalScrollIndicator={false}
        scrollEventThrottle={32}
        onScroll={(e) => {
          const past = e.nativeEvent.contentOffset.y > HERO_H - radius.sheet - insets.top;
          if (past !== pastHero) {
            setPastHero(past);
            setStatusBarStyle(past ? (isDark ? 'light' : 'dark') : 'light');
          }
        }}
      >
        <EventCover event={{ id: event.id, coverUrl: event.coverUrl, phase: undefined }} style={styles.hero} />
        <View style={[styles.heroBar, { top: insets.top + spacing.sm }]}>
          <CoverButton icon="back" label={t('common.back')} onPress={() => router.back()} testID="event-back" />
          <CoverButton icon="share" label={t('club.detail.share')} onPress={share} testID="event-share" />
        </View>
        <View style={styles.sheet}>
          <View style={styles.header}>
            <View style={styles.tagRow}>
              {event.status === 'PUBLISHED' ? (
                <EventPhasePill phase={event.phase} testID="event-detail-phase" />
              ) : (
                <EventStatusTag event={event} />
              )}
              {event.pausedAt ? <Tag label={t('club.event.pausedTag')} tone="warn" testID="event-paused" /> : null}
              {event.joined ? <Tag label={t('club.browse.joinedYes')} tone="green" /> : null}
            </View>
            {event.pausedAt ? (
              <Text style={styles.pausedNote} testID="event-paused-note">
                {t('club.event.pausedNote')}
              </Text>
            ) : null}
            <Text style={styles.title} accessibilityRole="header">
              {event.name.toLocaleUpperCase('vi')}
            </Text>
            <InfoRow icon="calendar" testID="event-detail-time">
              {when(event.startAt)}
              <Text style={styles.infoMuted}>{`  ${t('club.detail.to')}  `}</Text>
              {when(event.endAt)}
            </InfoRow>
            <InfoRow icon="clubs">{t('club.detail.club', { name: event.clubName })}</InfoRow>
            <InfoRow icon="chart">
              {t('club.detail.type', { type: distanceType ? t('club.browse.distance') : t('club.browse.fastest') })}
              {!distanceType && event.targetDistanceMeters
                ? ` · ${t('club.detail.target', { km: formatNumber(event.targetDistanceMeters / 1000, 1) })}`
                : ''}
            </InfoRow>
          </View>

          <UnderlineTabs tabs={tabs} value={tab} onChange={setTab} />

          <View style={[styles.tabBody, (tab === 'about' || tab === 'posts') && styles.tabBodyGrey]}>
            {tab === 'leaderboard' ? (
              <>
                <StatGrid stats={stats} />
                <Text style={styles.sectionTitle}>{t('club.detail.ranking')}</Text>
                {board.isPending ? (
                  <ActivityIndicator color={colors.primary} />
                ) : board.isError ? (
                  <ErrorState
                    title={t('club.event.boardError')}
                    message={getErrorMessage(board.error)}
                    actionLabel={t('common.retry')}
                    onAction={() => void board.refetch()}
                  />
                ) : board.data ? (
                  <RankList board={board.data} myUserId={userId} />
                ) : null}
              </>
            ) : tab === 'about' ? (
              <>
                <ParticipantsCard
                  users={(board.data?.entries.items ?? []).map((e) => e.user)}
                  total={event.participantCount}
                />
                <OverviewCard title={t('club.detail.descriptionTitle')} testID="event-description">
                  <ExpandableText
                    text={event.description || t('club.detail.noDescription')}
                    lines={6}
                    testID="event-description-text"
                  />
                  {event.creator?.displayName ? (
                    <Text style={styles.infoMuted}>{t('club.event.creator', { name: event.creator.displayName })}</Text>
                  ) : null}
                </OverviewCard>
                <OrganizerCard
                  clubName={event.clubName}
                  onOpenClub={() => router.push({ pathname: '/(tabs)/clubs/[clubId]', params: { clubId } })}
                />
                {isLeader && event.status === 'PENDING_APPROVAL' ? (
                  <View style={styles.approval}>
                    <Text variant="title">{t('club.event.approvalTitle')}</Text>
                    <View style={styles.tagRow}>
                      <Button
                        title={t('club.event.approve')}
                        loading={reviewEvent.isPending}
                        onPress={() =>
                          reviewEvent.mutate({ next: 'APPROVE' }, { onError: (e) => toast.error(getErrorMessage(e)) })
                        }
                        testID="event-approve"
                      />
                      <Button
                        title={t('club.event.reject')}
                        variant="danger-outline"
                        onPress={() => {
                          setAction('reject');
                          setReason('');
                        }}
                        testID="event-reject"
                      />
                    </View>
                  </View>
                ) : null}
                {canFinish ||
                canPause ||
                (canCancel && event.status !== 'CANCELLED' && event.status !== 'EXPIRED') ||
                event.joined ? (
                  <OverviewCard title={t('club.detail.manage')} testID="event-manage">
                    {canPause ? (
                      <Button
                        title={paused ? t('club.event.resume') : t('club.event.pause')}
                        variant="secondary"
                        onPress={onTogglePause}
                        loading={togglePause.isPending}
                        testID={paused ? 'event-resume' : 'event-pause'}
                      />
                    ) : null}
                    {canFinish ? (
                      <Button
                        title={t('club.detail.finish')}
                        onPress={() => setFinishOpen(true)}
                        loading={finish.isPending}
                        testID="event-finish"
                      />
                    ) : null}
                    {canCancel && event.status !== 'CANCELLED' && event.status !== 'EXPIRED' ? (
                      <View style={styles.management}>
                        <Button
                          title={t('club.event.cancel')}
                          variant="danger-outline"
                          onPress={() => {
                            setAction('cancel');
                            setReason('');
                          }}
                          style={styles.flex}
                          testID="event-cancel"
                        />
                        {canEdit ? (
                          <Button
                            title={t('common.edit')}
                            variant="secondary"
                            onPress={() =>
                              router.push({ pathname: '/(tabs)/clubs/events/new', params: { clubId, eventId } })
                            }
                            style={styles.flex}
                            testID="event-edit"
                          />
                        ) : null}
                      </View>
                    ) : null}
                    {event.joined ? (
                      <Button
                        title={t('club.event.leave')}
                        variant="secondary"
                        onPress={() => setLeaveOpen(true)}
                        testID="event-leave"
                      />
                    ) : null}
                  </OverviewCard>
                ) : null}
              </>
            ) : tab === 'posts' ? (
              <>
                {can(role, 'MANAGE_POSTS') ? (
                  <Button
                    title={t('club.detail.writePost')}
                    onPress={() => setWriting(true)}
                    testID="event-write-post"
                  />
                ) : null}
                {posts.isPending ? (
                  <ActivityIndicator color={colors.primary} />
                ) : posts.isError ? (
                  <ErrorState
                    title={t('club.detail.postsError')}
                    message={getErrorMessage(posts.error)}
                    actionLabel={t('common.retry')}
                    onAction={() => void posts.refetch()}
                  />
                ) : postRows.length === 0 ? (
                  <OverviewCard>
                    <Text style={styles.empty}>{t('club.detail.noPosts')}</Text>
                  </OverviewCard>
                ) : (
                  postRows.map((post) => <PostCard key={post.id} post={post} />)
                )}
                {posts.hasNextPage ? (
                  <Button
                    title={t('club.detail.morePosts')}
                    variant="secondary"
                    loading={posts.isFetchingNextPage}
                    onPress={() => void posts.fetchNextPage()}
                    testID="event-more-posts"
                  />
                ) : null}
              </>
            ) : flagged.isPending ? (
              <ActivityIndicator color={colors.primary} />
            ) : flagged.isError ? (
              <ErrorState
                title={t('club.event.flaggedError')}
                message={getErrorMessage(flagged.error)}
                actionLabel={t('common.retry')}
                onAction={() => void flagged.refetch()}
              />
            ) : (
              <View style={styles.flaggedList}>
                {runRows.length === 0 ? <Text style={styles.infoMuted}>{t('club.detail.noFlagged')}</Text> : null}
                {runRows.map((run) => (
                  <View key={run.runId} style={styles.flagRow}>
                    <View style={styles.row}>
                      <Text variant="body" weight="semibold">
                        {run.user.displayName}
                      </Text>
                      <Tag label={t('club.event.flagged')} tone="warn" />
                    </View>
                    <Text variant="caption">
                      {vnDateTime(run.startedAt)} · {(run.distanceMeters / 1000).toFixed(2)} km ·{' '}
                      {formatDuration(run.durationSeconds)}
                    </Text>
                    <Text variant="caption">{run.integrityReasons.join(', ')}</Text>
                    <Button
                      title={t('club.event.reviewRun')}
                      variant="secondary"
                      onPress={() => {
                        setSelectedRun(run);
                        setReviewSheet(true);
                      }}
                      testID={`review-run-${run.runId}`}
                    />
                  </View>
                ))}
              </View>
            )}
          </View>
        </View>
      </ScrollView>
      {pastHero ? (
        <View style={[styles.statusBackdrop, { height: insets.top }]} testID="event-status-backdrop" />
      ) : null}
      {footer ? <View style={[styles.footer, { paddingBottom: spacing.md }]}>{footer}</View> : null}
      <MyEventRunsSheet
        visible={runsOpen}
        runs={myRuns.data ?? []}
        loading={myRuns.isPending}
        onClose={() => setRunsOpen(false)}
        onSelect={(runId) => router.push({ pathname: '/run/[runId]', params: { runId } })}
      />
      <Dialog
        visible={finishOpen}
        title={t('club.detail.finishTitle')}
        message={t('club.detail.finishConfirm')}
        confirmLabel={t('club.detail.finish')}
        cancelLabel={t('common.cancel')}
        onCancel={() => setFinishOpen(false)}
        onConfirm={() =>
          finish.mutate(undefined, {
            onSuccess: () => {
              setFinishOpen(false);
              toast.show(t('club.detail.finished'));
              void eventQuery.refetch();
              void board.refetch();
            },
            onError: (e) => {
              setFinishOpen(false);
              toast.error(isApiError(e) && e.code === 5050 ? t('club.detail.notOngoing') : getErrorMessage(e));
            },
          })
        }
        testID="event-finish-dialog"
      />
      <PostEditorSheet
        key={writing ? 'post-new' : 'post-closed'}
        visible={writing}
        post={null}
        loading={uploadPostImage.isPending || createPost.isPending}
        onClose={() => setWriting(false)}
        onSave={(data) => void savePost(data)}
      />
      <Dialog
        visible={leaveOpen}
        title={t('club.event.leaveTitle')}
        message={t('club.event.leaveConfirm')}
        confirmLabel={t('club.event.leave')}
        cancelLabel={t('common.cancel')}
        onCancel={() => setLeaveOpen(false)}
        onConfirm={() =>
          leave.mutate(undefined, {
            onSuccess: () => setLeaveOpen(false),
            onError: (e) => toast.error(getErrorMessage(e)),
          })
        }
        testID="event-leave-dialog"
      />
      <Sheet
        visible={action === 'reject' || action === 'cancel' || (reviewSheet && action === 'disqualify')}
        onClose={() => {
          setAction(null);
          setReviewSheet(false);
        }}
        title={t(
          action === 'reject'
            ? 'club.event.reject'
            : action === 'cancel'
              ? 'club.event.cancel'
              : 'club.event.disqualify',
        )}
        testID="event-reason-sheet"
      >
        <Input
          label={t('club.event.reason')}
          value={reason}
          onChangeText={setReason}
          multiline
          maxLength={500}
          testID="event-action-reason"
        />
        <Button
          title={t('common.confirm')}
          disabled={reason.trim().length < 5}
          loading={reviewEvent.isPending || cancelEvent.isPending || reviewRun.isPending}
          onPress={() => void submitAction()}
          testID="event-action-submit"
        />
      </Sheet>
      <Sheet
        visible={reviewSheet && action === null}
        onClose={() => setReviewSheet(false)}
        title={t('club.event.reviewRun')}
        testID="flagged-run-review-sheet"
      >
        {selectedRun ? (
          <>
            <Text variant="body" weight="semibold">
              {selectedRun.user.displayName}
            </Text>
            <Text variant="caption">{selectedRun.integrityReasons.join(', ')}</Text>
            {track.isPending ? (
              <ActivityIndicator color={colors.primary} />
            ) : track.isError ? (
              <ErrorState
                title={t('club.event.trackError')}
                message={
                  isApiError(track.error) && track.error.code === 5049
                    ? t('club.event.trackUnavailable')
                    : getErrorMessage(track.error)
                }
                actionLabel={t('common.retry')}
                onAction={() => void track.refetch()}
              />
            ) : (
              <MapBase style={styles.map} initialBounds={bboxOf(coordinates.map((point) => [point.lng, point.lat]))}>
                <TrackLayer points={coordinates} />
              </MapBase>
            )}
            <View style={styles.tagRow}>
              <Button
                title={t('club.event.acceptRun')}
                variant="secondary"
                onPress={() =>
                  reviewRun.mutate(
                    { runId: selectedRun.runId, decision: 'ACCEPT' },
                    { onSuccess: () => setReviewSheet(false), onError: (e) => toast.error(getErrorMessage(e)) },
                  )
                }
                testID="flagged-run-accept"
              />
              <Button
                title={t('club.event.disqualify')}
                variant="danger-outline"
                onPress={() => {
                  setAction('disqualify');
                  setReason('');
                }}
                testID="flagged-run-disqualify"
              />
            </View>
          </>
        ) : null}
      </Sheet>
    </View>
  );
}

const HERO_H = 260;

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    root: { flex: 1, backgroundColor: colors.paper },
    flex: { flex: 1 },
    scroll: { paddingBottom: spacing.xxxl },
    hero: { height: HERO_H },
    statusBackdrop: { position: 'absolute', top: 0, left: 0, right: 0, backgroundColor: colors.paper },
    heroBar: {
      position: 'absolute',
      left: spacing.screen,
      right: spacing.screen,
      flexDirection: 'row',
      justifyContent: 'space-between',
    },
    sheet: {
      marginTop: -radius.sheet,
      borderTopLeftRadius: radius.sheet,
      borderTopRightRadius: radius.sheet,
      backgroundColor: colors.paper,
    },
    header: { gap: spacing.md, paddingHorizontal: spacing.screen, paddingTop: spacing.xl, paddingBottom: spacing.lg },
    title: { fontFamily: fonts.bold, fontSize: fontSizes.h2, lineHeight: fontSizes.h2 * 1.25, color: colors.ink },
    pausedNote: {
      fontFamily: fonts.medium,
      fontSize: fontSizes.sm,
      color: colors.warnText,
      backgroundColor: colors.warnSoft,
      paddingHorizontal: spacing.md,
      paddingVertical: spacing.sm,
      borderRadius: radius.input,
    },
    infoMuted: { fontFamily: fonts.regular, fontSize: fontSizes.base, color: colors.muted },
    tagRow: { flexDirection: 'row', gap: spacing.sm, alignItems: 'center', flexWrap: 'wrap' },
    tabBody: { gap: spacing.lg, paddingHorizontal: spacing.screen, paddingTop: spacing.lg },
    tabBodyGrey: { backgroundColor: colors.chip, paddingBottom: spacing.xl, minHeight: 400 },
    empty: { fontFamily: fonts.regular, fontSize: fontSizes.md, color: colors.muted, textAlign: 'center' },
    sectionTitle: { fontFamily: fonts.bold, fontSize: fontSizes.xl, color: colors.ink },
    description: {
      fontFamily: fonts.regular,
      fontSize: fontSizes.md,
      lineHeight: fontSizes.md * 1.55,
      color: colors.ink2,
    },
    approval: { backgroundColor: colors.warnSoft, borderRadius: radius.card, padding: spacing.md, gap: spacing.sm },
    flaggedList: { gap: spacing.sm },
    flagRow: {
      backgroundColor: colors.surface,
      padding: spacing.md,
      borderRadius: radius.card,
      borderWidth: sizes.border,
      borderColor: colors.line,
      gap: spacing.sm,
    },
    row: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    management: { flexDirection: 'row', gap: spacing.sm },
    footer: {
      paddingHorizontal: spacing.screen,
      paddingTop: spacing.md,
      borderTopWidth: sizes.border,
      borderTopColor: colors.line,
      backgroundColor: colors.paper,
    },
    map: { height: 260 },
  });
}
