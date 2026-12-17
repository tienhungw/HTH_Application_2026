import { useMemo, useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import Svg, { Circle, Defs, LinearGradient, Rect, Stop } from 'react-native-svg';
import { MapBase, TrackLayer, bboxOf, toLatLng, type Position } from '@/components/map';
import { Avatar, Icon, Text } from '@/components/ui';
import { brandColors, fonts, fontSizes, radius, shadows, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { formatDistanceValue, formatDuration, formatNumber, formatPace } from '@/utils/format';
import { greetingPeriod, vnDayMonth, vnHourMinute, vnParts } from '@/utils/vnTime';
import type { LastRun } from '../types';

/**
 * Các khối Trang chủ. Mỗi khối nhận dữ liệu qua props; HomeScreen gọi API riêng từng khối.
 */

/** Badge số: > 99 → "99+". */
export const badgeText = (n: number) => (n > 99 ? '99+' : String(n));

function Badge({ count, testID }: { count: number; testID: string }) {
  const { colors } = useTheme();
  const styles = createStyles(colors);
  if (count <= 0) {
    return null;
  }
  return (
    <View style={styles.badge} testID={testID}>
      <Text style={styles.badgeText}>{badgeText(count)}</Text>
    </View>
  );
}

export type GreetingHeaderProps = {
  name: string | null | undefined;
  avatarUrl?: string | null;
  chatUnread: number;
  notificationUnread: number;
  onAvatar: () => void;
  onSearch: () => void;
  onChat: () => void;
  onNotifications: () => void;
  now?: Date;
};

/** "Chào buổi sáng / trưa / chiều / tối" (giờ VN) + tên; avatar → Cá nhân; tìm kiếm, tin nhắn, thông báo. */
export function GreetingHeader(props: GreetingHeaderProps) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const [mountedAt] = useState(() => Date.now());
  const period = greetingPeriod(props.now ?? mountedAt);
  return (
    <View style={styles.header}>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={t('home.profile')}
        onPress={props.onAvatar}
        testID="home-avatar"
      >
        <Avatar name={props.name} uri={props.avatarUrl} size={sizes.avatar} />
      </Pressable>
      <View style={styles.flex}>
        <Text
          style={styles.greeting}
          numberOfLines={1}
          adjustsFontSizeToFit
          minimumFontScale={0.8}
          testID="home-greeting"
        >
          {`${t(`home.greeting.${period}`)},`}
        </Text>
        <Text style={styles.name} numberOfLines={1}>
          {props.name ?? ''}
        </Text>
      </View>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={t('home.search')}
        onPress={props.onSearch}
        style={styles.iconBtn}
        testID="home-search"
      >
        <Icon name="search" />
      </Pressable>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={t('home.chat', { count: props.chatUnread })}
        onPress={props.onChat}
        style={styles.iconBtn}
        testID="home-chat"
      >
        <Icon name="chat" />
        <Badge count={props.chatUnread} testID="home-chat-badge" />
      </Pressable>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={t('home.notifications', { count: props.notificationUnread })}
        onPress={props.onNotifications}
        style={styles.iconBtn}
        testID="home-bell"
      >
        <Icon name="bell" />
        <Badge count={props.notificationUnread} testID="home-bell-badge" />
      </Pressable>
    </View>
  );
}

/** Thanh nổi bật khi có buổi chạy dở (GET /runs/current). */
export function ActiveRunBar({ onPress }: { onPress: () => void }) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = createStyles(colors);
  return (
    <Pressable accessibilityRole="button" onPress={onPress} style={styles.activeRun} testID="home-active-run">
      <View style={styles.activeDot} />
      <Text variant="bodySm" weight="bold" color={colors.white} style={styles.flex}>
        {t('home.activeRun')}
      </Text>
      <Icon name="chevronRight" color={colors.white} />
    </Pressable>
  );
}

/** Tổng thời gian chạy dạng "giờ:phút" (12:05); không có thì 0:00. */
const hoursMinutes = (seconds: number) => {
  const s = Math.max(0, Math.floor(seconds));
  return `${Math.floor(s / 3600)}:${String(Math.floor((s % 3600) / 60)).padStart(2, '0')}`;
};

/** Thống kê chung (GET /runs/statistics?period=ALL): tổng km, tổng thời gian chạy, số buổi. Không có dữ liệu → 0. */
export function StatsCard({
  distanceMeters,
  durationSeconds,
  runCount,
}: {
  distanceMeters: number;
  durationSeconds: number;
  runCount: number;
}) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = createStyles(colors);
  return (
    <View style={styles.stats} testID="home-stats">
      <Svg style={StyleSheet.absoluteFill} viewBox="0 0 340 150" preserveAspectRatio="none">
        <Defs>
          <LinearGradient id="home-stats" x1="0" y1="0" x2="1" y2="1">
            <Stop offset="0" stopColor={brandColors.heroTop} />
            <Stop offset="1" stopColor={brandColors.heroBottom} />
          </LinearGradient>
        </Defs>
        <Rect x={0} y={0} width={340} height={150} fill="url(#home-stats)" />
        <Circle cx={310} cy={10} r={70} fill={brandColors.heroShape} />
        <Circle cx={30} cy={150} r={46} fill={brandColors.heroShape} />
      </Svg>
      <Text style={styles.statsTitle}>{t('home.statsTitle')}</Text>
      <View style={styles.statsRow}>
        <View style={styles.flex}>
          <View style={styles.statValueRow}>
            <Text style={styles.statValue} testID="home-total-km">
              {formatDistanceValue(distanceMeters, 1)}
            </Text>
            <Text style={styles.statUnit}>{t('home.kmUnit')}</Text>
          </View>
          <Text style={styles.statLabel}>{t('home.statDistance')}</Text>
        </View>
        <View style={styles.statDivider} />
        <View style={styles.flex}>
          <View style={styles.statValueRow}>
            <Text style={styles.statValue} testID="home-total-time">
              {hoursMinutes(durationSeconds)}
            </Text>
          </View>
          <Text style={styles.statLabel}>{t('home.statDuration')}</Text>
        </View>
      </View>
      <Text style={styles.statFoot} testID="home-total-runs">
        {t('home.runCount', { count: runCount, value: formatNumber(runCount) })}
      </Text>
    </View>
  );
}

/**
 * Lần chạy gần nhất: bản đồ tuyến đã chạy (trackPreview), km, thời gian, pace. Không có buổi chạy → HomeScreen ẩn
 * cả khối. Bản đồ không nhận chạm (cuộn trang mượt); bấm cả thẻ → chi tiết buổi chạy.
 */
export function LastRunCard({ run, onPress }: { run: LastRun; onPress: (id: string) => void }) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const coords = useMemo(() => {
    const raw = (run.trackPreview as { coordinates?: unknown } | undefined)?.coordinates;
    return (Array.isArray(raw) ? raw : []) as Position[];
  }, [run.trackPreview]);
  const points = useMemo(() => coords.map(toLatLng), [coords]);
  const bbox = useMemo(() => bboxOf(coords), [coords]);
  const started = run.startedAt ?? '';
  return (
    <Pressable
      accessibilityRole="button"
      onPress={() => run.id && onPress(run.id)}
      style={({ pressed }) => [styles.card, styles.lastRun, pressed && styles.pressed]}
      testID="home-last-run"
    >
      <View style={styles.mapBox} pointerEvents="none">
        {points.length > 1 ? (
          <MapBase style={StyleSheet.absoluteFill} initialBounds={bbox} testID="home-last-run-map">
            <TrackLayer points={points} />
          </MapBase>
        ) : (
          <View style={[StyleSheet.absoluteFill, styles.mapEmpty]}>
            <Icon name="run" size={sizes.icon + spacing.lg} color={colors.primary} />
          </View>
        )}
      </View>
      <View style={styles.lastRunBody}>
        <Text variant="caption" color={colors.muted}>
          {started
            ? `${t(`run.weekday.${vnParts(started).weekday}`)} ${vnDayMonth(started)} · ${vnHourMinute(started)}`
            : ''}
        </Text>
        <View style={styles.lastRunStats}>
          <RunStat value={formatDistanceValue(run.distanceMeters ?? 0)} unit="km" testID="home-last-run-km" />
          <RunStat value={formatDuration(run.activeDurationSeconds ?? 0)} testID="home-last-run-time" />
          <RunStat
            value={formatPace(run.averagePaceSecondsPerKm)}
            unit={t('common.paceUnit')}
            testID="home-last-run-pace"
          />
        </View>
      </View>
    </Pressable>
  );
}

function RunStat({ value, unit, testID }: { value: string; unit?: string; testID: string }) {
  const { colors } = useTheme();
  const styles = createStyles(colors);
  return (
    <View style={styles.runStat}>
      <Text style={styles.runStatValue} testID={testID}>
        {value}
      </Text>
      {unit ? <Text style={styles.runStatUnit}>{unit}</Text> : null}
    </View>
  );
}

/** Lỗi riêng của một khối (không làm hỏng cả màn). */
export function BlockError({ message, onRetry, testID }: { message: string; onRetry: () => void; testID: string }) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = createStyles(colors);
  return (
    <View style={[styles.card, styles.blockError]} testID={testID}>
      <Text variant="caption" color={colors.dangerText} style={styles.flex}>
        {message}
      </Text>
      <Pressable accessibilityRole="button" onPress={onRetry} hitSlop={10}>
        <Text variant="label" weight="semibold" color={colors.primary}>
          {t('common.retry')}
        </Text>
      </Pressable>
    </View>
  );
}

export function SectionTitle({
  title,
  action,
  onAction,
  testID,
}: {
  title: string;
  action?: string;
  onAction?: () => void;
  testID?: string;
}) {
  const { colors } = useTheme();
  const styles = createStyles(colors);
  return (
    <View style={styles.sectionTitle}>
      <Text style={styles.sectionText}>{title}</Text>
      {action && onAction ? (
        <Pressable accessibilityRole="link" onPress={onAction} hitSlop={10} testID={testID}>
          <Text style={styles.sectionAction}>{action}</Text>
        </Pressable>
      ) : null}
    </View>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    flex: { flex: 1 },
    pressed: { opacity: 0.9 },
    header: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      paddingLeft: spacing.screen,
      paddingRight: spacing.sm,
    },
    greeting: { fontFamily: fonts.bold, fontSize: fontSizes.xl, color: colors.ink },
    name: { fontFamily: fonts.regular, fontSize: fontSizes.md, color: colors.muted },
    iconBtn: { width: sizes.touch, height: sizes.touch, alignItems: 'center', justifyContent: 'center' },
    badge: {
      position: 'absolute',
      top: 6,
      right: 2,
      minWidth: 18,
      height: 18,
      paddingHorizontal: 4,
      borderRadius: 9,
      backgroundColor: colors.danger,
      alignItems: 'center',
      justifyContent: 'center',
    },
    badgeText: { fontFamily: fonts.bold, fontSize: 11, color: colors.white },
    activeRun: {
      marginHorizontal: spacing.screen,
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm + spacing.xxs,
      paddingVertical: spacing.md,
      paddingHorizontal: spacing.md + spacing.xxs,
      borderRadius: radius.input,
      backgroundColor: colors.success,
    },
    activeDot: { width: 10, height: 10, borderRadius: 5, backgroundColor: colors.white },
    stats: {
      marginHorizontal: spacing.screen,
      padding: spacing.xl,
      gap: spacing.md,
      borderRadius: radius.cardLg,
      overflow: 'hidden',
    },
    statsTitle: { fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.white, opacity: 0.9 },
    statsRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.lg },
    statValueRow: { flexDirection: 'row', alignItems: 'baseline', gap: spacing.xs },
    statValue: {
      fontFamily: fonts.number,
      fontSize: fontSizes.numMd + spacing.xs,
      lineHeight: 42,
      color: colors.white,
    },
    statUnit: { fontFamily: fonts.semibold, fontSize: fontSizes.lg, color: colors.white },
    statLabel: { fontFamily: fonts.regular, fontSize: fontSizes.base, color: colors.white, opacity: 0.85 },
    statDivider: { width: sizes.border, alignSelf: 'stretch', backgroundColor: colors.onDarkSoft },
    statFoot: { fontFamily: fonts.medium, fontSize: fontSizes.sm, color: colors.white, opacity: 0.85 },
    card: {
      marginHorizontal: spacing.screen,
      borderRadius: radius.cardLg,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
      ...shadows.card,
    },
    lastRun: { overflow: 'hidden' },
    mapBox: { height: 168, backgroundColor: colors.primarySoft },
    mapEmpty: { alignItems: 'center', justifyContent: 'center' },
    lastRunBody: { padding: spacing.lg, gap: spacing.sm },
    lastRunStats: { flexDirection: 'row', gap: spacing.lg },
    runStat: { flex: 1, flexDirection: 'row', alignItems: 'baseline', gap: spacing.xxs },
    runStatValue: { fontFamily: fonts.number, fontSize: fontSizes.numSm, color: colors.ink },
    runStatUnit: { fontFamily: fonts.medium, fontSize: fontSizes.sm, color: colors.muted },
    blockError: { flexDirection: 'row', alignItems: 'center', gap: spacing.md, padding: spacing.md },
    sectionTitle: {
      flexDirection: 'row',
      justifyContent: 'space-between',
      alignItems: 'center',
      paddingHorizontal: spacing.screen,
    },
    sectionText: { fontFamily: fonts.bold, fontSize: fontSizes.xxl, color: colors.ink },
    sectionAction: { fontFamily: fonts.semibold, fontSize: fontSizes.lg, color: colors.primary },
  });
