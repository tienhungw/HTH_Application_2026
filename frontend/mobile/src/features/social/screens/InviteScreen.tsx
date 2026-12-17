import { useMemo, useState } from 'react';
import { Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { router, useLocalSearchParams } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { MapBase, RouteLayer, bboxOf, encodePolyline, toLatLng, type Position } from '@/components/map';
import { Avatar, Button, Header, Icon, Input, Screen, Text, toast } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { useRouteDetail } from '@/features/route';
import { formatDistanceValue, formatNumber } from '@/utils/format';
import { DateTimePickerSheet } from '../components/DateTimePickerSheet';
import { weekdayDate } from '../components/Invitations';
import { fetchConversationWith, useCreateInvitation, usePublicProfile } from '../hooks';
import { checkSchedule, nextRoundHour, vnDateTimeToUtc } from '../logic';
import { SOCIAL_LIMITS, SocialError } from '../types';

/**
 * F5 Mời chạy — bước cuối của luồng: Hồ sơ bạn bè "Mời chạy" → E1 mục tiêu → E3 gợi ý tuyến → E4 "Chọn tuyến này"
 * → màn này (?routeId=…): tuyến đã chọn, ngày giờ (giờ tròn kế tiếp, cách hiện tại 5 phút – 7 ngày) và mô tả lời mời
 * (≤ 200 ký tự). POST /run-invitations {inviteeId, message, scheduledAt, routeId, routeDistanceMeters, routePolyline};
 * server đặt thẻ "Lời mời chạy" vào đoạn chat hai người và gửi thông báo cho người được mời → mở đoạn chat.
 * Lỗi: 4006 "Hai bạn chưa là bạn bè"; 4011 đã có lời mời chờ; 4013 thời gian không hợp lệ (đánh dấu ô thời gian).
 */
const POLYLINE_MAX = 20000;
const ROUTE_MIN_M = 100;
const ROUTE_MAX_M = 100000;
const CHAT_OPEN_DELAY_MS = 400;

/** Mã hoá tuyến; quá dài thì bỏ bớt điểm (giữ đầu, cuối) tới khi vừa giới hạn của server. */
function polylineOf(coords: readonly Position[]): string | undefined {
  if (coords.length < 2) return undefined;
  let pts = coords.map(toLatLng);
  let encoded = encodePolyline(pts);
  while (encoded.length > POLYLINE_MAX && pts.length > 2) {
    const last = pts[pts.length - 1];
    pts = pts.filter((_, i) => i % 2 === 0);
    if (last && pts[pts.length - 1] !== last) pts.push(last);
    encoded = encodePolyline(pts);
  }
  return encoded.length <= POLYLINE_MAX ? encoded : undefined;
}

export function InviteScreen({ initialNow }: { initialNow?: number } = {}) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const { userId, routeId } = useLocalSearchParams<{ userId: string; routeId?: string }>();
  const profile = usePublicProfile(userId);
  const routeDetail = useRouteDetail(routeId || undefined);
  const create = useCreateInvitation();
  const [now] = useState(() => initialNow ?? Date.now());
  const [when, setWhen] = useState(() => nextRoundHour(now));
  const [message, setMessage] = useState('');
  const [picker, setPicker] = useState(false);
  const [timeError, setTimeError] = useState<string | null>(null);

  const route = routeDetail.route;
  const coords = useMemo(() => (route?.geometry.coordinates ?? []) as Position[], [route]);
  const mapRoutes = useMemo(
    () => (route && coords.length > 1 ? [{ id: route.properties.routeId, coordinates: coords }] : []),
    [route, coords],
  );
  const bbox = useMemo(() => bboxOf(coords), [coords]);

  const reasonText = (reason: 'past' | 'tooSoon' | 'tooFar') =>
    t(`social.invite.time.${reason}`, {
      min: SOCIAL_LIMITS.scheduleMinAheadMinutes,
      days: SOCIAL_LIMITS.scheduleMaxAheadDays,
    });

  const chooseRoute = () => {
    if (!userId) return;
    if (routeId && router.canGoBack()) {
      router.back(); // quay về chi tiết tuyến / danh sách gợi ý để đổi tuyến
    } else {
      router.push({ pathname: '/run/goal', params: { invite: userId } });
    }
  };

  const submit = async () => {
    if (!userId) return;
    const check = checkSchedule(when.date, when.time, Date.now());
    if (!check.ok) {
      setTimeError(reasonText(check.reason));
      return;
    }
    const distance = route?.properties.distanceM;
    const withRoute = route && typeof distance === 'number' && distance >= ROUTE_MIN_M && distance <= ROUTE_MAX_M;
    const polyline = withRoute ? polylineOf(coords) : undefined;
    try {
      await create.mutateAsync({
        inviteeId: userId,
        message: message.trim() || undefined,
        scheduledAt: check.iso,
        ...(withRoute && polyline
          ? { routeId: route.properties.routeId, routeDistanceMeters: Math.round(distance), routePolyline: polyline }
          : {}),
      });
      toast.show(t('social.invite.sent'));
      // Rời luồng chọn tuyến, về hồ sơ bạn bè rồi mở đoạn chat (có thẻ lời mời vừa tạo). Mở chat sau khi stack
      // dismiss xong, đẩy màn ngay lập tức sẽ bị bỏ qua.
      const conversation = await fetchConversationWith(userId).catch(() => null);
      router.dismissTo({ pathname: '/social/friend/[userId]', params: { userId } });
      const conversationId = conversation?.id;
      if (conversationId) {
        setTimeout(
          () => router.push({ pathname: '/social/chat/[conversationId]', params: { conversationId } }),
          CHAT_OPEN_DELAY_MS,
        );
      }
    } catch (e) {
      if (isApiError(e) && e.code === SocialError.INVALID_SCHEDULE_TIME) {
        setTimeError(t('social.invite.time.invalid'));
      } else if (isApiError(e) && e.code === SocialError.NOT_FRIENDS) {
        toast.error(t('social.invite.notFriends'));
      } else if (isApiError(e) && e.code === SocialError.RUN_INVITATION_ALREADY_PENDING) {
        toast.error(t('social.invite.alreadyPending'));
      } else {
        toast.error(getErrorMessage(e));
      }
    }
  };

  const iso = vnDateTimeToUtc(when.date, when.time);
  const name = profile.data?.displayName ?? '';
  const p = route?.properties;
  return (
    <Screen
      header={<Header title={t('social.invite.title')} />}
      padded={false}
      edges={['top', 'bottom']}
      footer={
        <Button
          title={t('social.invite.submit')}
          size="lg"
          onPress={() => void submit()}
          loading={create.isPending}
          testID="invite-submit"
        />
      }
    >
      <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
        <View style={styles.who}>
          <Avatar name={name} uri={profile.data?.avatarUrl} size={sizes.avatar} />
          <View style={styles.flex}>
            <Text style={styles.whoLabel}>{t('social.invite.to')}</Text>
            <Text style={styles.whoName} numberOfLines={1} testID="invite-name">
              {name}
            </Text>
          </View>
        </View>

        <View style={styles.field}>
          <Text style={styles.label}>{t('social.invite.routeLabel')}</Text>
          {route && p ? (
            <View style={styles.routeCard} testID="invite-route">
              <View style={styles.routeMap} pointerEvents="none">
                <MapBase style={StyleSheet.absoluteFill} initialBounds={bbox} testID="invite-route-map">
                  <RouteLayer routes={mapRoutes} selectedId={p.routeId} />
                </MapBase>
              </View>
              <View style={styles.routeInfo}>
                <View style={styles.routeStat}>
                  <Text style={styles.routeValue}>{`${formatDistanceValue(p.distanceM)} km`}</Text>
                  <Text style={styles.routeLabel}>{t('social.invite.routeDistance')}</Text>
                </View>
                {typeof p.estimatedDurationSec === 'number' ? (
                  <View style={styles.routeStat}>
                    <Text style={styles.routeValue}>
                      {`${formatNumber(Math.max(1, Math.round(p.estimatedDurationSec / 60)))} ${t('social.invite.minutes')}`}
                    </Text>
                    <Text style={styles.routeLabel}>{t('social.invite.routeDuration')}</Text>
                  </View>
                ) : null}
                <Pressable accessibilityRole="button" onPress={chooseRoute} hitSlop={8} testID="invite-change-route">
                  <Text style={styles.link}>{t('social.invite.changeRoute')}</Text>
                </Pressable>
              </View>
            </View>
          ) : (
            <Pressable
              accessibilityRole="button"
              onPress={chooseRoute}
              style={styles.pickRoute}
              testID="invite-pick-route"
            >
              <Icon name="locate" size={sizes.icon} color={colors.primary} />
              <Text style={styles.link}>
                {routeId && routeDetail.isPending ? t('common.loading') : t('social.invite.pickRoute')}
              </Text>
            </Pressable>
          )}
        </View>

        <View style={styles.field}>
          <Text style={styles.label}>{t('social.invite.whenLabel')}</Text>
          <Pressable
            accessibilityRole="button"
            onPress={() => setPicker(true)}
            style={[styles.timeBox, timeError ? styles.timeBoxError : null]}
            testID="invite-time"
          >
            <Icon name="calendar" size={sizes.iconSm} color={colors.muted} />
            <Text variant="body">{`${when.time}, ${weekdayDate(iso, t)}`}</Text>
          </Pressable>
          {timeError ? (
            <Text variant="caption" color={colors.danger} testID="invite-time-error">
              {timeError}
            </Text>
          ) : null}
        </View>

        <Input
          label={t('social.invite.descriptionLabel')}
          placeholder={t('social.invite.descriptionPlaceholder')}
          value={message}
          onChangeText={setMessage}
          maxLength={SOCIAL_LIMITS.invitationMessageMax}
          multiline
          hint={`${message.length}/${SOCIAL_LIMITS.invitationMessageMax}`}
          testID="invite-message"
        />
      </ScrollView>
      <DateTimePickerSheet
        visible={picker}
        date={when.date}
        time={when.time}
        now={now}
        onClose={() => setPicker(false)}
        onConfirm={(date, time) => {
          setPicker(false);
          setWhen({ date, time });
          const check = checkSchedule(date, time, Date.now());
          setTimeError(check.ok ? null : reasonText(check.reason));
        }}
      />
    </Screen>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    flex: { flex: 1 },
    content: { padding: spacing.screen, gap: spacing.xl },
    who: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    whoLabel: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    whoName: { fontFamily: fonts.bold, fontSize: fontSizes.xl, color: colors.ink },
    field: { gap: spacing.sm },
    label: { fontFamily: fonts.semibold, fontSize: fontSizes.base, color: colors.ink },
    routeCard: {
      borderRadius: radius.cardLg,
      borderWidth: sizes.border,
      borderColor: colors.line,
      overflow: 'hidden',
      backgroundColor: colors.surface,
    },
    routeMap: { height: 180, backgroundColor: colors.primarySoft },
    routeInfo: { flexDirection: 'row', alignItems: 'center', gap: spacing.xl, padding: spacing.md },
    routeStat: { gap: spacing.xxs },
    routeValue: { fontFamily: fonts.semibold, fontSize: fontSizes.lg, color: colors.ink },
    routeLabel: { fontFamily: fonts.regular, fontSize: fontSizes.xs, color: colors.muted },
    link: { fontFamily: fonts.semibold, fontSize: fontSizes.base, color: colors.primary, marginLeft: 'auto' },
    pickRoute: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      minHeight: sizes.input,
      paddingHorizontal: spacing.md,
      borderRadius: radius.input,
      borderWidth: sizes.border,
      borderStyle: 'dashed',
      borderColor: colors.primary,
      backgroundColor: colors.primarySoft,
    },
    timeBox: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      minHeight: sizes.input,
      paddingHorizontal: spacing.md,
      borderRadius: radius.input,
      borderWidth: sizes.border,
      borderColor: colors.inputBorder,
      backgroundColor: colors.surface,
    },
    timeBoxError: { borderColor: colors.danger },
  });
}
