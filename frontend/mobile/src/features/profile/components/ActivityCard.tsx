import { useMemo, useState } from 'react';
import { Pressable, Share, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { MapBase, TrackLayer, bboxOf, toLatLng, type Position } from '@/components/map';
import { Avatar, Icon, Text } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { ShareToClubSheet } from '@/features/club';
import type { RunSummary } from '@/features/run';
import { formatDistanceValue, formatDuration, formatPace } from '@/utils/format';
import { greetingPeriod, vnDayMonthYear, vnHourMinute } from '@/utils/vnTime';

/**
 * Một buổi chạy trong "Danh sách hoạt động" (trang cá nhân của mình hoặc của bạn bè), theo mẫu thẻ hoạt động:
 * avatar + tên, ngày giờ · nguồn; tiêu đề theo buổi; 3 số liệu (giá trị lớn, nhãn nhỏ); bản đồ đường chạy bo góc;
 * hàng thao tác: chia sẻ (buổi của mình → chia sẻ lên CLB; của bạn bè → chia sẻ ra ngoài). Bấm thẻ → chi tiết.
 */
type RunWithTrack = RunSummary & { trackPreview?: { coordinates?: unknown } | null };

export function ActivityCard({
  run,
  ownerName,
  ownerAvatar,
  mine,
  onPress,
}: {
  run: RunWithTrack;
  ownerName: string;
  ownerAvatar?: string | null;
  mine: boolean;
  onPress: (id: string) => void;
}) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const [shareOpen, setShareOpen] = useState(false);
  const coords = useMemo(() => {
    const raw = run.trackPreview?.coordinates;
    return (Array.isArray(raw) ? raw : []) as Position[];
  }, [run.trackPreview]);
  const points = useMemo(() => coords.map(toLatLng), [coords]);
  const bbox = useMemo(() => bboxOf(coords), [coords]);
  const started = run.startedAt ?? '';
  const title = t(`club.activity.defaultTitle.${greetingPeriod(started ? new Date(started) : new Date())}`);
  const stats = [
    { value: `${formatDistanceValue(run.distanceMeters ?? 0)} km`, label: t('club.activity.distance') },
    { value: formatDuration(run.activeDurationSeconds ?? 0), label: t('club.activity.movingTime') },
    { value: `${formatPace(run.averagePaceSecondsPerKm)} ${t('common.paceUnit')}`, label: t('club.activity.avgPace') },
  ];
  const share = () => {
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
  return (
    <View style={styles.card} testID={`activity-${run.id}`}>
      <Pressable accessibilityRole="button" onPress={() => run.id && onPress(run.id)} style={styles.body}>
        <View style={styles.head}>
          <Avatar name={ownerName} uri={ownerAvatar} size={sizes.avatar} />
          <View style={styles.flex}>
            <Text style={styles.name} numberOfLines={1}>
              {ownerName}
            </Text>
            <View style={styles.metaRow}>
              <Icon name="run" size={14} color={colors.muted} />
              <Text style={styles.meta} numberOfLines={1}>
                {started
                  ? `${vnDayMonthYear(started)} - ${vnHourMinute(started)} • ${t('profile.activity.source')}`
                  : ''}
              </Text>
            </View>
          </View>
          <Icon name="chevronRight" size={sizes.iconSm} color={colors.muted} />
        </View>
        <Text style={styles.title} numberOfLines={1}>
          {title}
        </Text>
        <View style={styles.stats}>
          {stats.map((s) => (
            <View key={s.label} style={styles.stat}>
              <Text style={styles.statValue} numberOfLines={1} adjustsFontSizeToFit minimumFontScale={0.8}>
                {s.value}
              </Text>
              <Text style={styles.statLabel} numberOfLines={2}>
                {s.label}
              </Text>
            </View>
          ))}
        </View>
        <View style={styles.map} pointerEvents="none">
          {points.length > 1 ? (
            <MapBase style={StyleSheet.absoluteFill} initialBounds={bbox} testID={`activity-map-${run.id}`}>
              <TrackLayer points={points} />
            </MapBase>
          ) : (
            <View style={[StyleSheet.absoluteFill, styles.noMap]}>
              <Icon name="locate" size={sizes.icon + spacing.sm} color={colors.primary} />
              <Text style={styles.meta}>{t('profile.activity.noMap')}</Text>
            </View>
          )}
        </View>
      </Pressable>
      <View style={styles.actions}>
        <Pressable
          accessibilityRole="button"
          accessibilityLabel={mine ? t('club.activity.shareToClub') : t('club.detail.share')}
          onPress={share}
          hitSlop={8}
          style={styles.action}
          testID={`activity-share-${run.id}`}
        >
          <Icon name="share" color={colors.ink2} />
          <Text style={styles.actionText}>{mine ? t('club.activity.shareToClub') : t('club.detail.share')}</Text>
        </Pressable>
      </View>
      {shareOpen && run.id ? (
        <ShareToClubSheet visible runId={run.id} defaultTitle={title} onClose={() => setShareOpen(false)} />
      ) : null}
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    flex: { flex: 1 },
    card: { backgroundColor: colors.surface, marginBottom: spacing.sm, paddingBottom: spacing.md },
    body: { gap: spacing.md, paddingTop: spacing.lg, paddingHorizontal: spacing.screen },
    head: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    name: { fontFamily: fonts.semibold, fontSize: fontSizes.lg, color: colors.ink },
    metaRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.xs, marginTop: spacing.xxs },
    meta: { flexShrink: 1, fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    title: { fontFamily: fonts.bold, fontSize: fontSizes.h2, color: colors.ink },
    stats: { flexDirection: 'row', gap: spacing.md },
    stat: { flex: 1, gap: spacing.xxs },
    statValue: { fontFamily: fonts.semibold, fontSize: fontSizes.xxl, color: colors.ink },
    statLabel: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    map: { height: 200, borderRadius: radius.cardLg, overflow: 'hidden', backgroundColor: colors.primarySoft },
    noMap: { alignItems: 'center', justifyContent: 'center', gap: spacing.xs },
    actions: { flexDirection: 'row', paddingHorizontal: spacing.screen, paddingTop: spacing.md },
    action: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    actionText: { fontFamily: fonts.medium, fontSize: fontSizes.base, color: colors.ink2 },
  });
}
