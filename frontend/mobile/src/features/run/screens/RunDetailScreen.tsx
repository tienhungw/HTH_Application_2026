import { useMemo, useState } from 'react';
import { ActivityIndicator, Pressable, ScrollView, Share, StyleSheet, View, useWindowDimensions } from 'react-native';
import { router, useLocalSearchParams } from 'expo-router';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useTranslation } from 'react-i18next';
import { MapBase, RouteLayer, TrackLayer, bboxOf, mergeBbox, toLatLng, type Position } from '@/components/map';
import { Avatar, ErrorState, Icon, Tag, Text } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { ShareToClubSheet } from '@/features/club';
import { useMyProfile } from '@/features/profile';
import { ShareRunButton, usePublicProfile } from '@/features/social';
import { formatDistanceValue, formatDuration, formatNumber, formatPace } from '@/utils/format';
import { greetingPeriod, vnDayMonthYear, vnHourMinute } from '@/utils/vnTime';
import { RatingSection } from '../components/RatingSection';
import { ShareToClubButton } from '../components/ShareToClubButton';
import { StatusTimeline } from '../components/RunDetailParts';
import { HeartRateSection, LapsSection, PaceSection } from '../components/RunDetailSections';
import { useHeartRateSeries, useRunDetail } from '../hooks';
import { RunError } from '../types';

/**
 * E8 Chi tiết buổi chạy (theo mẫu): bản đồ lớn phía trên (tuyến nhạt + vệt đã chạy) với nút quay lại / chia sẻ;
 * bên dưới: người chạy, ngày giờ • Chạy bộ, tiêu đề buổi, quãng đường lớn, lưới chỉ số, nguồn; Vòng hoạt động;
 * Tốc độ; Nhịp tim. Nhịp bước / độ cao không có dữ liệu → ẩn.
 * ?ownerId=… → buổi chạy của bạn bè (GET /runs/users/{id}/{runId}, 7016 khi không còn là bạn): chỉ xem + chia sẻ ra
 * ngoài. Buổi của mình: chia sẻ lên CLB / gửi bạn bè, đánh giá (E7) và mốc trạng thái.
 */
const MAP_HEIGHT = 340;

function lineCoords(geometry: unknown): Position[] {
  const coords = (geometry as { coordinates?: unknown } | null | undefined)?.coordinates;
  return Array.isArray(coords) ? (coords.filter((c) => Array.isArray(c) && c.length >= 2) as Position[]) : [];
}

export function RunDetailScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const insets = useSafeAreaInsets();
  const { runId, ownerId } = useLocalSearchParams<{ runId: string; ownerId?: string }>();
  const owner = ownerId || undefined;
  const { width } = useWindowDimensions();
  const detail = useRunDetail(runId, true, owner);
  const hr = useHeartRateSeries(runId, owner);
  const me = useMyProfile();
  const friend = usePublicProfile(owner);
  const [shareOpen, setShareOpen] = useState(false);
  const run = detail.data;
  const mine = !owner || owner === me.data?.userId;
  const ownerName = (mine ? me.data?.displayName : friend.data?.displayName) ?? '';
  const ownerAvatar = mine ? me.data?.avatarUrl : friend.data?.avatarUrl;

  const route = useMemo(() => lineCoords(run?.routeGeometry), [run?.routeGeometry]);
  const track = useMemo(() => lineCoords(run?.trackGeometry), [run?.trackGeometry]);
  const trackPoints = useMemo(() => track.map(toLatLng), [track]);
  const bbox = useMemo(() => mergeBbox([bboxOf(route), bboxOf(track)]), [route, track]);
  const routes = useMemo(
    () => (route.length > 1 ? [{ id: run?.routeId ?? 'route', coordinates: route }] : []),
    [route, run?.routeId],
  );

  const back = () => (router.canGoBack() ? router.back() : router.replace('/(tabs)'));
  const title = t(
    `club.activity.defaultTitle.${greetingPeriod(run?.startedAt ? new Date(run.startedAt) : new Date())}`,
  );
  const share = () => {
    if (!run) return;
    if (mine) {
      setShareOpen(true);
      return;
    }
    void Share.share({
      message: t('club.activity.shareMessage', {
        name: ownerName,
        km: formatDistanceValue(run.distanceMeters ?? 0),
        time: formatDuration(run.activeDurationSeconds ?? 0),
      }),
    });
  };

  const floating = (
    <View style={[styles.floating, { top: insets.top + spacing.sm }]} pointerEvents="box-none">
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={t('common.back')}
        onPress={back}
        style={styles.roundBtn}
        testID="run-detail-back"
      >
        <Icon name="back" />
      </Pressable>
      {run && run.status !== 'DISCARDED' ? (
        <Pressable
          accessibilityRole="button"
          accessibilityLabel={t('club.detail.share')}
          onPress={share}
          style={styles.roundBtn}
          testID="run-detail-share"
        >
          <Icon name="share" />
        </Pressable>
      ) : null}
    </View>
  );

  if (detail.isPending || !run) {
    const notFound = isApiError(detail.error) && detail.error.code === RunError.RUN_NOT_FOUND;
    const notFriend = isApiError(detail.error) && detail.error.code === RunError.NOT_FRIEND;
    return (
      <View style={[styles.safe, { paddingTop: insets.top + sizes.touch + spacing.md }]}>
        {detail.isPending ? (
          <ActivityIndicator style={styles.loading} color={colors.primary} testID="run-detail-loading" />
        ) : (
          <ErrorState
            title={
              notFriend
                ? t('social.profile.lockedTitle')
                : notFound
                  ? t('run.detail.notFound')
                  : t('run.detail.loadError')
            }
            message={notFound || notFriend ? undefined : getErrorMessage(detail.error)}
            actionLabel={notFound || notFriend ? t('common.back') : t('common.retry')}
            onAction={notFound || notFriend ? back : () => void detail.refetch()}
            testID="run-detail-error"
          />
        )}
        {floating}
      </View>
    );
  }

  const chartWidth = width - spacing.screen * 2;
  const hrText = (v: number | undefined) => (typeof v === 'number' && v > 0 ? `${formatNumber(v)} bpm` : '--');
  const elapsed =
    run.startedAt && run.finishedAt
      ? Math.max(0, Math.round((new Date(run.finishedAt).getTime() - new Date(run.startedAt).getTime()) / 1000))
      : null;
  const grid = [
    { value: formatDuration(run.activeDurationSeconds ?? 0), label: t('run.view.movingTime') },
    { value: `${formatPace(run.averagePaceSecondsPerKm)} ${t('common.paceUnit')}`, label: t('run.view.avgPace') },
    { value: elapsed !== null ? formatDuration(elapsed) : '--', label: t('run.view.elapsed') },
    { value: `${formatNumber(Math.round(run.calories ?? 0))} kcal`, label: t('run.view.calories') },
    { value: hrText(run.averageHeartRate), label: t('run.view.avgHr') },
    { value: hrText(run.maxHeartRate), label: t('run.view.maxHr') },
  ];

  return (
    <View style={styles.safe} testID="run-detail">
      <ScrollView contentContainerStyle={styles.scroll}>
        <View style={styles.map}>
          <MapBase style={StyleSheet.absoluteFill} initialBounds={bbox} testID="run-detail-map">
            <RouteLayer routes={routes} selectedId={null} showEndpoints={false} />
            <TrackLayer points={trackPoints} />
          </MapBase>
          {trackPoints.length < 2 && routes.length === 0 ? (
            <View style={[StyleSheet.absoluteFill, styles.noMap]} pointerEvents="none">
              <Icon name="locate" size={sizes.icon + spacing.sm} color={colors.primary} />
              <Text style={styles.meta}>{t('profile.activity.noMap')}</Text>
            </View>
          ) : null}
          {floating}
        </View>

        <View style={styles.sheet}>
          <View style={styles.ownerRow}>
            <Avatar name={ownerName} uri={ownerAvatar} size={sizes.avatar} />
            <View style={styles.flex}>
              <Text style={styles.ownerName} numberOfLines={1}>
                {ownerName}
              </Text>
              <View style={styles.metaRow}>
                <Icon name="run" size={14} color={colors.muted} />
                <Text style={styles.meta} numberOfLines={1}>
                  {run.startedAt
                    ? `${vnDayMonthYear(run.startedAt)} - ${vnHourMinute(run.startedAt)} • ${t('run.view.running')}`
                    : t('run.view.running')}
                </Text>
              </View>
            </View>
          </View>
          <Text style={styles.title}>{title}</Text>
          {run.integrityStatus === 'SUSPECTED' || run.integrityStatus === 'CONFIRMED_CHEAT' ? (
            <View style={styles.tags}>
              {run.integrityStatus === 'SUSPECTED' ? (
                <Tag label={t('run.live.reviewing')} tone="warn" testID="detail-suspected" />
              ) : (
                <Tag label={t('run.detail.notCounted')} tone="danger" testID="detail-cheat" />
              )}
            </View>
          ) : null}
          <View>
            <Text style={styles.bigValue} testID="run-detail-km">
              {formatDistanceValue(run.distanceMeters ?? 0)}
              <Text style={styles.bigUnit}> km</Text>
            </Text>
            <Text style={styles.statLabel}>{t('run.view.distance')}</Text>
          </View>
          <View style={styles.grid}>
            {grid.map((g) => (
              <View key={g.label} style={styles.cell}>
                <Text style={styles.cellValue} numberOfLines={1} adjustsFontSizeToFit minimumFontScale={0.8}>
                  {g.value}
                </Text>
                <Text style={styles.statLabel}>{g.label}</Text>
              </View>
            ))}
          </View>
          <View style={styles.source}>
            <Icon name="watch" size={sizes.iconSm} color={colors.muted} />
            <Text style={styles.meta}>{t('run.view.source')}</Text>
            <Text style={styles.sourceValue}>{t('profile.activity.source')}</Text>
          </View>
        </View>

        <LapsSection splits={run.splits ?? []} totalMeters={run.distanceMeters ?? 0} />
        <PaceSection
          splits={run.splits ?? []}
          totalMeters={run.distanceMeters ?? 0}
          movingSeconds={run.activeDurationSeconds ?? 0}
          averagePace={run.averagePaceSecondsPerKm}
          width={chartWidth}
        />
        {hr.isPending ? (
          <ActivityIndicator style={styles.loading} color={colors.muted} />
        ) : (
          <HeartRateSection series={hr.data} average={run.averageHeartRate} max={run.maxHeartRate} width={chartWidth} />
        )}

        {mine && run.status !== 'DISCARDED' ? (
          <View style={styles.ownSection}>
            <RatingSection key={run.rating?.editableUntil ?? 'new'} runId={run.id ?? runId} rating={run.rating} />
            <View style={styles.shareButtons}>
              <ShareToClubButton runId={run.id ?? runId} startedAt={run.startedAt} />
              <ShareRunButton runId={run.id ?? runId} />
            </View>
            <StatusTimeline items={run.statusTimeline ?? []} />
          </View>
        ) : null}
      </ScrollView>
      {shareOpen && run.id ? (
        <ShareToClubSheet visible runId={run.id} defaultTitle={title} onClose={() => setShareOpen(false)} />
      ) : null}
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    safe: { flex: 1, backgroundColor: colors.paper },
    flex: { flex: 1 },
    loading: { marginVertical: spacing.xxl },
    scroll: { paddingBottom: spacing.xxxl },
    map: { height: MAP_HEIGHT, backgroundColor: colors.primarySoft },
    noMap: { alignItems: 'center', justifyContent: 'center', gap: spacing.xs },
    floating: {
      position: 'absolute',
      left: spacing.screen,
      right: spacing.screen,
      flexDirection: 'row',
      justifyContent: 'space-between',
    },
    roundBtn: {
      width: sizes.touch,
      height: sizes.touch,
      borderRadius: radius.pill,
      backgroundColor: colors.surface,
      alignItems: 'center',
      justifyContent: 'center',
      shadowColor: colors.ink,
      shadowOpacity: 0.15,
      shadowRadius: 6,
      shadowOffset: { width: 0, height: 2 },
      elevation: 3,
    },
    sheet: {
      marginTop: -spacing.xl,
      borderTopLeftRadius: radius.cardLg,
      borderTopRightRadius: radius.cardLg,
      backgroundColor: colors.surface,
      paddingHorizontal: spacing.screen,
      paddingTop: spacing.xl,
      paddingBottom: spacing.xl,
      gap: spacing.lg,
    },
    ownerRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    ownerName: { fontFamily: fonts.semibold, fontSize: fontSizes.lg, color: colors.ink },
    metaRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.xs, marginTop: spacing.xxs },
    meta: { flexShrink: 1, fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    title: { fontFamily: fonts.bold, fontSize: fontSizes.h2, color: colors.ink },
    tags: { flexDirection: 'row', gap: spacing.sm },
    bigValue: {
      fontFamily: fonts.bold,
      fontSize: fontSizes.numMd,
      lineHeight: fontSizes.numMd * 1.25,
      color: colors.ink,
    },
    bigUnit: { fontFamily: fonts.semibold, fontSize: fontSizes.xl, color: colors.ink },
    statLabel: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    grid: { flexDirection: 'row', flexWrap: 'wrap', rowGap: spacing.lg },
    cell: { width: '50%', gap: spacing.xxs, paddingRight: spacing.md },
    cellValue: { fontFamily: fonts.semibold, fontSize: fontSizes.xxl, color: colors.ink },
    source: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      paddingTop: spacing.md,
      borderTopWidth: sizes.border,
      borderTopColor: colors.line,
    },
    sourceValue: { marginLeft: 'auto', fontFamily: fonts.semibold, fontSize: fontSizes.sm, color: colors.ink },
    ownSection: { borderTopWidth: spacing.sm, borderTopColor: colors.chip, paddingTop: spacing.md },
    shareButtons: { gap: spacing.sm, paddingHorizontal: spacing.screen, paddingTop: spacing.lg },
  });
}
