import { useMemo, useState } from 'react';
import { Modal, Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { SafeAreaView } from 'react-native-safe-area-context';
import { MapBase, RouteLayer, bboxOf, decodePolyline, toPosition } from '@/components/map';
import { Button, Icon, Text, toast } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { formatDistanceValue } from '@/utils/format';
import { vnHourMinute } from '@/utils/vnTime';
import { useInvitations, useRespondInvitation } from '../hooks';
import { SocialError, type ChatMessage, type RunInvitation } from '../types';
import { InvitationStatusTag, weekdayDate } from './Invitations';

/**
 * Thẻ "Lời mời chạy" trong đoạn chat (tin INVITE do server đặt khi tạo lời mời): bản đồ tuyến (polyline trong
 * routeSnapshot), giờ hẹn, mô tả lời mời. Trạng thái lấy từ GET /run-invitations (SENT với người mời, RECEIVED với người
 * được mời). Người được mời, lời mời còn chờ → Từ chối / Chấp nhận (PATCH; 4012 → tải lại trạng thái).
 * Bấm bản đồ → xem tuyến toàn màn (chỉ xem, không tự bắt đầu chạy).
 */
export function InviteMessageCard({ message, mine }: { message: ChatMessage; mine: boolean }) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const snap = message.route;
  const invitationId = snap?.invitationId;
  const list = useInvitations(mine ? 'SENT' : 'RECEIVED');
  const respond = useRespondInvitation();
  const [override, setOverride] = useState<RunInvitation | null>(null);
  const [viewer, setViewer] = useState(false);
  const polyline = snap?.polyline;
  const coords = useMemo(() => (polyline ? decodePolyline(polyline).map(toPosition) : []), [polyline]);
  const routes = useMemo(() => (coords.length > 1 ? [{ id: 'invite', coordinates: coords }] : []), [coords]);
  const bbox = useMemo(() => bboxOf(coords), [coords]);
  const found = useMemo(
    () => (list.data?.pages ?? []).flatMap((p) => p.items ?? []).find((i) => i.id === invitationId) ?? null,
    [list.data, invitationId],
  );
  const inv = override ?? found;
  const status = inv?.status;
  const when = snap?.scheduledAt ?? inv?.scheduledAt;

  const answer = async (action: 'ACCEPT' | 'DECLINE') => {
    if (!invitationId) return;
    try {
      setOverride(await respond.mutateAsync({ id: invitationId, action }));
      toast.show(t(action === 'ACCEPT' ? 'social.invite.accepted' : 'social.invite.declined'));
    } catch (e) {
      if (isApiError(e) && e.code === SocialError.RUN_INVITATION_NOT_PENDING) {
        await list.refetch();
        toast.show(e.message || t('social.invite.notPending'));
      } else {
        toast.error(getErrorMessage(e));
      }
    }
  };

  return (
    <View
      style={[styles.card, mine && styles.cardMine]}
      testID={`invite-message-${message.id ?? message.clientMessageId}`}
    >
      <View style={styles.head}>
        <View style={styles.badge}>
          <Icon name="run" size={sizes.iconSm} color={colors.primary} />
        </View>
        <Text style={styles.title}>{t('social.chat.inviteTitle')}</Text>
        {status ? <InvitationStatusTag status={status} /> : null}
      </View>
      {routes.length > 0 ? (
        <Pressable
          accessibilityRole="button"
          accessibilityLabel={t('social.chat.inviteViewRoute')}
          onPress={() => setViewer(true)}
          style={styles.map}
          testID="invite-message-map"
        >
          <View style={StyleSheet.absoluteFill} pointerEvents="none">
            <MapBase style={StyleSheet.absoluteFill} initialBounds={bbox}>
              <RouteLayer routes={routes} selectedId="invite" />
            </MapBase>
          </View>
        </Pressable>
      ) : null}
      <View style={styles.info}>
        {snap?.distanceMeters ? (
          <View style={styles.stat}>
            <Text style={styles.statValue}>{`${formatDistanceValue(snap.distanceMeters)} km`}</Text>
            <Text style={styles.statLabel}>{t('social.invite.routeDistance')}</Text>
          </View>
        ) : null}
        {when ? (
          <View style={styles.stat}>
            <Text style={styles.statValue}>{vnHourMinute(when)}</Text>
            <Text style={styles.statLabel}>{weekdayDate(when, t)}</Text>
          </View>
        ) : null}
      </View>
      {message.content ? (
        <Text style={styles.message} testID="invite-message-text">
          {message.content}
        </Text>
      ) : null}
      {!mine && status === 'PENDING' ? (
        <View style={styles.actions}>
          <View style={styles.flex}>
            <Button
              title={t('social.invite.decline')}
              variant="secondary"
              disabled={respond.isPending}
              onPress={() => void answer('DECLINE')}
              testID="invite-message-decline"
            />
          </View>
          <View style={styles.flex}>
            <Button
              title={t('social.invite.accept')}
              loading={respond.isPending}
              onPress={() => void answer('ACCEPT')}
              testID="invite-message-accept"
            />
          </View>
        </View>
      ) : null}

      <Modal visible={viewer} animationType="slide" onRequestClose={() => setViewer(false)}>
        <View style={styles.viewer}>
          <MapBase style={StyleSheet.absoluteFill} initialBounds={bbox} testID="invite-route-viewer">
            <RouteLayer routes={routes} selectedId="invite" />
          </MapBase>
          <SafeAreaView edges={['top']} style={styles.viewerTop} pointerEvents="box-none">
            <Pressable
              accessibilityRole="button"
              accessibilityLabel={t('common.close')}
              onPress={() => setViewer(false)}
              style={styles.roundBtn}
              testID="invite-route-viewer-close"
            >
              <Icon name="close" />
            </Pressable>
          </SafeAreaView>
          {snap?.distanceMeters ? (
            <View style={styles.viewerInfo}>
              <Text style={styles.statValue}>{`${formatDistanceValue(snap.distanceMeters)} km`}</Text>
              {when ? <Text style={styles.statLabel}>{`${vnHourMinute(when)}, ${weekdayDate(when, t)}`}</Text> : null}
            </View>
          ) : null}
        </View>
      </Modal>
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    flex: { flex: 1 },
    card: {
      width: 300,
      gap: spacing.sm,
      padding: spacing.md,
      borderRadius: radius.cardLg,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
    },
    cardMine: { borderColor: colors.primary },
    head: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    badge: {
      width: 28,
      height: 28,
      borderRadius: radius.pill,
      backgroundColor: colors.primarySoft,
      alignItems: 'center',
      justifyContent: 'center',
    },
    title: { flex: 1, fontFamily: fonts.bold, fontSize: fontSizes.md, color: colors.ink },
    map: { height: 130, borderRadius: radius.card, overflow: 'hidden', backgroundColor: colors.primarySoft },
    info: { flexDirection: 'row', gap: spacing.xl },
    stat: { gap: spacing.xxs },
    statValue: { fontFamily: fonts.semibold, fontSize: fontSizes.lg, color: colors.ink },
    statLabel: { fontFamily: fonts.regular, fontSize: fontSizes.xs, color: colors.muted },
    message: { fontFamily: fonts.regular, fontSize: fontSizes.base, color: colors.ink2 },
    actions: { flexDirection: 'row', gap: spacing.sm },
    viewer: { flex: 1, backgroundColor: colors.paper },
    viewerTop: { position: 'absolute', left: spacing.screen, top: spacing.sm },
    roundBtn: {
      width: sizes.touch,
      height: sizes.touch,
      borderRadius: radius.pill,
      backgroundColor: colors.surface,
      alignItems: 'center',
      justifyContent: 'center',
      elevation: 3,
    },
    viewerInfo: {
      position: 'absolute',
      left: spacing.screen,
      right: spacing.screen,
      bottom: spacing.xxl,
      padding: spacing.lg,
      borderRadius: radius.cardLg,
      backgroundColor: colors.surface,
      gap: spacing.xxs,
      elevation: 3,
    },
  });
}
