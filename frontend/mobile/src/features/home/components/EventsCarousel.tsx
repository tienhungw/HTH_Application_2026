import { FlatList, StyleSheet, useWindowDimensions, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Button, Icon, Tag, Text } from '@/components/ui';
import { fonts, fontSizes, radius, shadows, sizes, spacing } from '@/constants/theme';
import { EventCover, eventDateLine } from '@/features/club';
import { useTheme } from '@/hooks/useTheme';
import type { ClubEvent } from '../types';

/**
 * Sự kiện nổi bật cuộn ngang: ảnh bìa lớn + nhãn giai đoạn, tag loại (+ "Đã tham gia"), tên in hoa đậm, dòng ngày,
 * số người tham gia, nút "Xem chi tiết" lam full chiều ngang.
 */
const COVER_H = 168;

export function EventHighlightCard({
  event,
  width,
  onOpen,
}: {
  event: ClubEvent;
  width: number;
  onOpen: (eventId: string, clubId: string) => void;
}) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const distance = event.type === 'DISTANCE_CHALLENGE';
  const open = () => event.id && event.clubId && onOpen(event.id, event.clubId);
  return (
    <View style={[styles.card, { width }]} testID={`event-${event.id}`}>
      <EventCover event={{ id: event.id ?? '', coverUrl: event.coverUrl, phase: event.phase }} style={styles.cover} />
      <View style={styles.body}>
        <View style={styles.tags}>
          <Tag
            label={distance ? t('club.browse.distance') : t('club.browse.fastest')}
            tone="blue"
            testID={`event-type-${event.id}`}
          />
          {event.joined ? <Tag label={t('club.browse.joinedYes')} tone="green" /> : null}
        </View>
        <Text style={styles.name} numberOfLines={2}>
          {(event.name ?? '').toLocaleUpperCase('vi')}
        </Text>
        <View style={styles.meta}>
          <Icon name="calendar" size={sizes.iconSm} color={colors.primary} />
          <Text style={styles.metaText} numberOfLines={1}>
            {eventDateLine({ startAt: event.startAt ?? '', endAt: event.endAt ?? '', phase: event.phase }, t)}
          </Text>
        </View>
        <View style={styles.meta}>
          <Icon name="friends" size={sizes.iconSm} color={colors.primary} />
          <Text style={styles.metaText} numberOfLines={1}>
            {t('home.event.participants', { count: event.participantCount ?? 0 })}
          </Text>
        </View>
        <Button
          title={t('home.event.detail')}
          size="lg"
          onPress={open}
          style={styles.button}
          testID={`event-open-${event.id}`}
        />
      </View>
    </View>
  );
}

export function EventsCarousel({
  events,
  onOpen,
}: {
  events: ClubEvent[];
  onOpen: (eventId: string, clubId: string) => void;
}) {
  const styles = useStyles();
  const { width } = useWindowDimensions();
  const cardWidth = Math.round(Math.min(width * 0.8, 360));
  return (
    <FlatList
      horizontal
      data={events}
      keyExtractor={(e) => e.id ?? ''}
      renderItem={({ item }) => <EventHighlightCard event={item} width={cardWidth} onOpen={onOpen} />}
      showsHorizontalScrollIndicator={false}
      snapToInterval={cardWidth + spacing.lg}
      decelerationRate="fast"
      contentContainerStyle={styles.list}
      testID="home-events"
    />
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    list: { paddingHorizontal: spacing.screen, gap: spacing.lg, paddingBottom: spacing.sm },
    card: {
      borderRadius: radius.cardLg,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
      overflow: 'hidden',
      ...shadows.card,
    },
    cover: { height: COVER_H },
    body: { padding: spacing.lg, gap: spacing.md },
    tags: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
    name: { fontFamily: fonts.bold, fontSize: fontSizes.xl, lineHeight: fontSizes.xl * 1.3, color: colors.ink },
    meta: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    metaText: { flex: 1, fontFamily: fonts.regular, fontSize: fontSizes.md, color: colors.ink2 },
    button: { marginTop: spacing.xs },
  });
}
