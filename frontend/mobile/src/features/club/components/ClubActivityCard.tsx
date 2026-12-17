import { useMemo } from 'react';
import { Pressable, Share, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { MapBase, TrackLayer, bboxOf, decodePolyline, toPosition } from '@/components/map';
import { Avatar, Icon, Text } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { formatDistanceValue, formatDuration, formatPace } from '@/utils/format';
import { vnDayMonthYear, vnHourMinute } from '@/utils/vnTime';
import type { ClubActivity } from '../types';

/**
 * Một buổi chạy được chia sẻ lên CLB (mẫu "Hoạt động" người dùng chọn): avatar + tên, ngày giờ; tiêu đề đậm;
 * 3 số liệu (giá trị lớn ở trên, nhãn xám nhỏ ở dưới); bản đồ đường chạy bo góc; hàng thao tác (chia sẻ, gỡ).
 */
export function ClubActivityCard({
  activity,
  onDelete,
}: {
  activity: ClubActivity;
  onDelete?: (activity: ClubActivity) => void;
}) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const points = useMemo(() => (activity.polyline ? decodePolyline(activity.polyline) : []), [activity.polyline]);
  const bbox = useMemo(() => bboxOf(points.map(toPosition)), [points]);
  const stats = [
    { value: `${formatDistanceValue(activity.distanceMeters)} km`, label: t('club.activity.distance') },
    { value: formatDuration(activity.durationSeconds), label: t('club.activity.movingTime') },
    {
      value: `${formatPace(activity.averagePaceSecondsPerKm)} ${t('common.paceUnit')}`,
      label: t('club.activity.avgPace'),
    },
  ];
  const share = () =>
    void Share.share({
      message: t('club.activity.shareMessage', {
        name: activity.user?.displayName ?? '',
        km: formatDistanceValue(activity.distanceMeters),
        time: formatDuration(activity.durationSeconds),
      }),
    });
  return (
    <View style={styles.card} testID={`club-activity-${activity.id}`}>
      <View style={styles.head}>
        <Avatar name={activity.user?.displayName} uri={activity.user?.avatarUrl} size={sizes.avatar} />
        <View style={styles.flex}>
          <Text style={styles.name} numberOfLines={1}>
            {activity.user?.displayName ?? ''}
          </Text>
          <View style={styles.metaRow}>
            <Icon name="run" size={14} color={colors.muted} />
            <Text style={styles.meta} numberOfLines={1}>
              {`${vnDayMonthYear(activity.startedAt)} - ${vnHourMinute(activity.startedAt)} • ${t('common.appName')}`}
            </Text>
          </View>
        </View>
      </View>
      <Text style={styles.title} numberOfLines={2}>
        {activity.title}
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
          <MapBase style={StyleSheet.absoluteFill} initialBounds={bbox} testID={`club-activity-map-${activity.id}`}>
            <TrackLayer points={points} />
          </MapBase>
        ) : (
          <View style={[StyleSheet.absoluteFill, styles.noMap]}>
            <Icon name="locate" size={sizes.icon + spacing.sm} color={colors.primary} />
            <Text style={styles.meta}>{t('club.activity.noMap')}</Text>
          </View>
        )}
      </View>
      <View style={styles.actions}>
        <Pressable accessibilityRole="button" accessibilityLabel={t('club.detail.share')} onPress={share} hitSlop={8}>
          <Icon name="share" color={colors.ink2} />
        </Pressable>
        {activity.deletable && onDelete ? (
          <Pressable
            accessibilityRole="button"
            accessibilityLabel={t('club.activity.remove')}
            onPress={() => onDelete(activity)}
            hitSlop={8}
            testID={`club-activity-delete-${activity.id}`}
          >
            <Icon name="trash" color={colors.muted} />
          </Pressable>
        ) : null}
      </View>
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    flex: { flex: 1 },
    card: {
      gap: spacing.md,
      paddingVertical: spacing.lg,
      paddingHorizontal: spacing.screen,
      backgroundColor: colors.surface,
      marginBottom: spacing.sm,
    },
    head: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    name: { fontFamily: fonts.semibold, fontSize: fontSizes.lg, color: colors.ink },
    metaRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.xs, marginTop: spacing.xxs },
    meta: { flexShrink: 1, fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    title: { fontFamily: fonts.bold, fontSize: fontSizes.h2, color: colors.ink },
    stats: { flexDirection: 'row', gap: spacing.md },
    stat: { flex: 1, gap: spacing.xxs },
    statValue: { fontFamily: fonts.semibold, fontSize: fontSizes.xxl, color: colors.ink },
    statLabel: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    map: { height: 220, borderRadius: radius.cardLg, overflow: 'hidden', backgroundColor: colors.primarySoft },
    noMap: { alignItems: 'center', justifyContent: 'center', gap: spacing.xs },
    actions: { flexDirection: 'row', alignItems: 'center', gap: spacing.xl },
  });
}
