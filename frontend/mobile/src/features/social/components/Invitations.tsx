import { useEffect, useMemo, useState } from 'react';
import { ActivityIndicator, Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Avatar, Button, Sheet, Tag, Text, toast, type TagTone } from '@/components/ui';
import { radius, shadows, sizes, spacing } from '@/constants/theme';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { useSocialSheets } from '@/stores/socialSheets';
import { vnDayMonthYear, vnHourMinute, vnParts } from '@/utils/vnTime';
import { useInvitations, useRespondInvitation } from '../hooks';
import { invitationWhen } from '../logic';
import { SocialError, type InvitationStatus, type RunInvitation } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * Lời mời chạy (U9, U10): thẻ trong F6 và popup C4 (C4-InviteDetail.dc.html).
 */
const STATUS_TONE: Record<InvitationStatus, TagTone> = {
  PENDING: 'warn',
  ACCEPTED: 'green',
  DECLINED: 'gray',
  CANCELLED: 'gray',
  EXPIRED: 'gray',
};

export function InvitationStatusTag({ status, past }: { status: InvitationStatus; past?: boolean }) {
  const { t } = useTranslation();
  if (status === 'ACCEPTED') {
    return (
      <Tag
        label={past ? t('social.invite.status.PAST') : t('social.invite.status.ACCEPTED')}
        tone={past ? 'dark' : 'green'}
      />
    );
  }
  return <Tag label={t(`social.invite.status.${status}`)} tone={STATUS_TONE[status]} />;
}

/** Ngày dạng "CN, 23/11/2026". */
export function weekdayDate(iso: string, t: (k: string) => string) {
  return `${t(`run.weekdayShort.${vnParts(iso).weekday}`)}, ${vnDayMonthYear(iso)}`;
}

export function RunInvitationCard({
  invitation,
  myId,
  children,
  onPress,
  past,
}: {
  invitation: RunInvitation;
  myId: string | null;
  children?: React.ReactNode;
  onPress?: () => void;
  past?: boolean;
}) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const mine = invitation.inviter?.userId === myId;
  const other = mine ? invitation.invitee : invitation.inviter;
  const when = invitation.scheduledAt ?? '';
  return (
    <Pressable disabled={!onPress} onPress={onPress} style={styles.card} testID={`invitation-${invitation.id}`}>
      <View style={styles.cardRow}>
        <Avatar name={other?.displayName} uri={other?.avatarUrl} />
        <View style={styles.flex}>
          <Text variant="bodySm" weight="semibold">
            {mine
              ? t('social.invite.youInvited', { name: other?.displayName ?? '' })
              : t('social.invite.invitedYou', { name: other?.displayName ?? '' })}
          </Text>
          {when ? <Text variant="caption">{`${vnHourMinute(when)}, ${weekdayDate(when, t)}`}</Text> : null}
          {invitation.message ? (
            <Text variant="caption" color={colors.ink2} numberOfLines={2}>
              {`"${invitation.message}"`}
            </Text>
          ) : null}
        </View>
        {invitation.status ? <InvitationStatusTag status={invitation.status} past={past} /> : null}
      </View>
      {children ? <View style={styles.cardActions}>{children}</View> : null}
    </Pressable>
  );
}

/**
 * C4 popup lời mời (mở từ thông báo RUN_INVITATION_RECEIVED hoặc thẻ F6). Không có API lấy một lời mời theo id → tìm
 * trong GET /run-invitations?direction=RECEIVED (tải thêm tối đa 5 trang); không thấy → "Lời mời không còn".
 * PENDING → Chấp nhận / Từ chối (PATCH); 4012 (không còn chờ, ví dụ hết hạn) → hiện trạng thái hiện tại.
 */
const MAX_PAGES = 5;

export function RunInvitationSheet() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const invitationId = useSocialSheets((s) => s.invitationId);
  const close = useSocialSheets((s) => s.closeInvitation);
  const visible = invitationId !== null;
  const received = useInvitations('RECEIVED');
  const respond = useRespondInvitation();
  const [override, setOverride] = useState<RunInvitation | null>(null);

  const found = useMemo(
    () => (received.data?.pages ?? []).flatMap((p) => p.items ?? []).find((i) => i.id === invitationId) ?? null,
    [received.data, invitationId],
  );
  const pages = received.data?.pages.length ?? 0;
  const { hasNextPage, isFetchingNextPage, fetchNextPage } = received;
  useEffect(() => {
    if (visible && !found && hasNextPage && !isFetchingNextPage && pages < MAX_PAGES) {
      void fetchNextPage();
    }
  }, [visible, found, hasNextPage, isFetchingNextPage, pages, fetchNextPage]);

  const inv = override?.id === invitationId ? override : found;
  const loading = visible && !inv && (received.isPending || (hasNextPage && pages < MAX_PAGES));

  const answer = async (action: 'ACCEPT' | 'DECLINE') => {
    if (!inv?.id) {
      return;
    }
    try {
      const updated = await respond.mutateAsync({ id: inv.id, action });
      setOverride(updated);
      toast.show(t(action === 'ACCEPT' ? 'social.invite.accepted' : 'social.invite.declined'));
      close();
    } catch (e) {
      if (isApiError(e) && e.code === SocialError.RUN_INVITATION_NOT_PENDING) {
        await received.refetch();
        toast.show(e.message || t('social.invite.notPending'));
      } else {
        toast.error(getErrorMessage(e));
      }
    }
  };

  const when = inv?.scheduledAt ? invitationWhen(inv.scheduledAt) : null;
  return (
    <Sheet visible={visible} onClose={close} testID="invitation-sheet">
      {loading ? (
        <ActivityIndicator color={colors.primary} />
      ) : !inv ? (
        <Text variant="bodySm" testID="invitation-gone">
          {t('social.invite.gone')}
        </Text>
      ) : (
        <View style={styles.sheet}>
          <View style={styles.cardRow}>
            <Avatar name={inv.inviter?.displayName} uri={inv.inviter?.avatarUrl} size={sizes.avatarLg} />
            <View style={styles.flex}>
              <Text variant="caption">{t('social.invite.popupTitle')}</Text>
              <Text variant="title">
                {t('social.invite.invitedYouShort', { name: inv.inviter?.displayName ?? '' })}
              </Text>
            </View>
          </View>
          {when ? (
            <Text variant="bodySm" testID="invitation-when">
              {t('social.invite.when', { name: inv.inviter?.displayName ?? '', time: when.time, date: when.date })}
            </Text>
          ) : null}
          {inv.message ? (
            <View style={styles.message}>
              <Text variant="caption">{t('social.invite.message')}</Text>
              <Text variant="bodySm">{inv.message}</Text>
            </View>
          ) : null}
          {inv.status === 'PENDING' ? (
            <>
              {inv.expiresAt ? (
                <Text variant="caption">
                  {t('social.invite.expires', {
                    time: vnHourMinute(inv.expiresAt),
                    date: vnDayMonthYear(inv.expiresAt),
                  })}
                </Text>
              ) : null}
              <View style={styles.actions}>
                <Button
                  title={t('social.invite.decline')}
                  variant="secondary"
                  style={styles.flex}
                  disabled={respond.isPending}
                  onPress={() => void answer('DECLINE')}
                  testID="invitation-decline"
                />
                <Button
                  title={t('social.invite.accept')}
                  style={styles.flex}
                  loading={respond.isPending}
                  onPress={() => void answer('ACCEPT')}
                  testID="invitation-accept"
                />
              </View>
            </>
          ) : inv.status ? (
            <View style={styles.statusRow} testID="invitation-status">
              <InvitationStatusTag
                status={inv.status}
                past={inv.status === 'ACCEPTED' && Date.parse(inv.scheduledAt ?? '') < received.dataUpdatedAt}
              />
            </View>
          ) : null}
        </View>
      )}
    </Sheet>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    flex: { flex: 1 },
    card: {
      marginHorizontal: spacing.lg,
      marginBottom: spacing.sm,
      padding: spacing.md,
      borderRadius: radius.card,
      backgroundColor: colors.surface,
      gap: spacing.sm,
      ...shadows.card,
    },
    cardRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    cardActions: { flexDirection: 'row', gap: spacing.sm, justifyContent: 'flex-end', flexWrap: 'wrap' },
    sheet: { gap: spacing.md },
    message: { gap: spacing.xxs, padding: spacing.md, borderRadius: radius.input, backgroundColor: colors.chip },
    actions: { flexDirection: 'row', gap: spacing.sm },
    statusRow: { flexDirection: 'row' },
  });
}
