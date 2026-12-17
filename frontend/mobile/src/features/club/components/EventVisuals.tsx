import type { ReactNode } from 'react';
import { Image, Pressable, StyleSheet, View, type StyleProp, type ViewStyle } from 'react-native';
import type { TFunction } from 'i18next';
import { useTranslation } from 'react-i18next';
import Svg, { Defs, LinearGradient, Rect, Stop, Text as SvgText } from 'react-native-svg';
import { Icon, Tag, Text } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { vnDayMonthYear } from '@/utils/vnTime';
import type { ClubEvent, EventPhase } from '../types';

/**
 * Phần nhìn của sự kiện dùng chung cho Trang chủ (thẻ nổi bật) và "Xem tất cả" (thẻ ngang):
 * ảnh bìa (coverUrl; không có thì nền lam nhạt + chữ VataS mờ), nhãn giai đoạn ở góc trái trên, dòng ngày.
 */

const DAY_MS = 24 * 60 * 60 * 1000;

/** Đang diễn ra: "Kết thúc trong N ngày"; còn lại: "dd/MM/yyyy - dd/MM/yyyy". */
export function eventDateLine(event: Pick<ClubEvent, 'startAt' | 'endAt' | 'phase'>, t: TFunction, now = Date.now()) {
  if (event.phase === 'ONGOING' && event.endAt) {
    const days = Math.ceil((new Date(event.endAt).getTime() - now) / DAY_MS);
    return days <= 0 ? t('club.browse.endsToday') : t('club.browse.endsIn', { count: days });
  }
  if (!event.startAt || !event.endAt) {
    return '';
  }
  return `${vnDayMonthYear(event.startAt)} - ${vnDayMonthYear(event.endAt)}`;
}

export function EventPhasePill({ phase, testID }: { phase?: EventPhase | null; testID?: string }) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = useStyles();
  if (!phase) {
    return null;
  }
  const bg = phase === 'ONGOING' ? colors.primary : phase === 'UPCOMING' ? colors.purple : colors.pillEnded;
  const label =
    phase === 'ONGOING'
      ? t('club.browse.ongoing')
      : phase === 'UPCOMING'
        ? t('club.browse.upcoming')
        : t('club.browse.ended');
  return (
    <View style={[styles.pill, { backgroundColor: bg }]} testID={testID}>
      <Text style={styles.pillText}>{label}</Text>
    </View>
  );
}

/** Ảnh bìa + nhãn giai đoạn. children vẽ đè (ví dụ chữ trên ảnh). */
export function EventCover({
  event,
  style,
  compact = false,
  children,
}: {
  event: Pick<ClubEvent, 'id' | 'coverUrl' | 'phase'>;
  style?: StyleProp<ViewStyle>;
  compact?: boolean;
  children?: ReactNode;
}) {
  const { colors } = useTheme();
  const styles = useStyles();
  const gradientId = `cover-${event.id}`;
  return (
    <View style={[styles.cover, style]}>
      {event.coverUrl ? (
        <Image source={{ uri: event.coverUrl }} style={StyleSheet.absoluteFill} resizeMode="cover" />
      ) : (
        <Svg style={StyleSheet.absoluteFill} viewBox="0 0 300 160" preserveAspectRatio="xMidYMid slice">
          <Defs>
            <LinearGradient id={gradientId} x1="0" y1="0" x2="1" y2="1">
              <Stop offset="0" stopColor={colors.primarySoft} />
              <Stop offset="1" stopColor={colors.surface} />
            </LinearGradient>
          </Defs>
          <Rect x={0} y={0} width={300} height={160} fill={`url(#${gradientId})`} />
          <SvgText
            x={150}
            y={100}
            textAnchor="middle"
            fontFamily={fonts.number}
            fontSize={64}
            fill={colors.primary}
            opacity={0.12}
          >
            VataS
          </SvgText>
        </Svg>
      )}
      <View style={compact ? styles.pillSlotCompact : styles.pillSlot}>
        <EventPhasePill phase={event.phase} testID={`event-phase-${event.id}`} />
      </View>
      {children}
    </View>
  );
}

/** Thẻ ngang trong "Xem tất cả": ảnh bìa trái, tag loại, tên, dòng ngày, số người. */
export function EventListCard({ event, onPress }: { event: ClubEvent; onPress: () => void }) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = useStyles();
  const distance = event.type === 'DISTANCE_CHALLENGE';
  return (
    <Pressable
      accessibilityRole="button"
      onPress={onPress}
      style={({ pressed }) => [styles.listCard, pressed && styles.pressed]}
      testID={`event-row-${event.id}`}
    >
      <EventCover event={event} style={styles.listCover} compact />
      <View style={styles.listBody}>
        <View style={styles.tagRow}>
          <Tag label={distance ? t('club.browse.distance') : t('club.browse.fastest')} tone="blue" />
        </View>
        <Text style={styles.listName} numberOfLines={2}>
          {event.name}
        </Text>
        <View style={styles.metaRow}>
          <Icon name="calendar" size={sizes.iconSm - spacing.xxs} color={colors.primary} />
          <Text style={styles.meta} numberOfLines={1} adjustsFontSizeToFit minimumFontScale={0.8}>
            {eventDateLine(event, t)}
          </Text>
        </View>
        <View style={styles.metaRow}>
          <Icon name="friends" size={sizes.iconSm - spacing.xxs} color={colors.primary} />
          <Text style={styles.meta} numberOfLines={1}>
            {t('club.browse.participants', { count: event.participantCount ?? 0 })}
          </Text>
        </View>
      </View>
    </Pressable>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    cover: { overflow: 'hidden', backgroundColor: colors.primarySoft },
    pillSlot: { position: 'absolute', left: spacing.md, top: spacing.md },
    pillSlotCompact: { position: 'absolute', left: spacing.sm, top: spacing.sm },
    pill: { borderRadius: radius.pill, paddingHorizontal: spacing.md, paddingVertical: spacing.xs + spacing.xxs },
    pillText: { fontFamily: fonts.medium, fontSize: fontSizes.base, color: colors.white },
    listCard: {
      flexDirection: 'row',
      gap: spacing.md,
      padding: spacing.sm + spacing.xxs,
      borderRadius: radius.cardLg,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
    },
    pressed: { opacity: 0.85 },
    listCover: { width: 120, height: 104, borderRadius: radius.card },
    listBody: { flex: 1, gap: spacing.xs + spacing.xxs, justifyContent: 'center' },
    tagRow: { flexDirection: 'row' },
    listName: { fontFamily: fonts.bold, fontSize: fontSizes.lg, lineHeight: fontSizes.lg * 1.3, color: colors.ink },
    metaRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    meta: { flex: 1, fontFamily: fonts.regular, fontSize: fontSizes.base, color: colors.ink2 },
  });
}
