import { useEffect, useMemo, useState } from 'react';
import { ActivityIndicator, FlatList, RefreshControl, StyleSheet, View } from 'react-native';
import { router } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { Button, Chip, Dialog, ErrorState, Header, Screen, Text, toast } from '@/components/ui';
import { spacing } from '@/constants/theme';
import { useMyProfile } from '@/features/profile';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { useSession } from '@/stores/session';
import { useSocialSheets } from '@/stores/socialSheets';
import { RunInvitationCard } from '../components/Invitations';
import { useCancelInvitation, useInvitations, useRespondInvitation } from '../hooks';
import { canStartAppointment, classifyInvitations, untilParts } from '../logic';
import { SocialError, type RunInvitation } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * F6 Lịch hẹn chạy (F6-RunDates.dc.html). Gộp GET /run-invitations?direction=RECEIVED và SENT rồi chia tab:
 * - Sắp tới: lời mời đã chấp nhận, nhãn "Lịch hẹn", còn x giờ y phút; "Bắt đầu" bật từ 15 phút trước giờ hẹn → /run/goal.
 *   TODO(api): chưa có trường gắn buổi chạy với lịch hẹn. Backend chỉ cho hủy lời mời PENDING nên không có "Hủy hẹn".
 * - Lời mời: đã nhận (Chấp nhận / Từ chối), đã gửi (Thu hồi, hỏi lại).
 * - Đã qua: "Đã qua" / Đã từ chối / Đã hủy / Hết hạn. TODO(api): "Đã chạy cùng" / "Bỏ lỡ" cần dữ liệu buổi chạy.
 * Thông báo RUN_INVITATION_* qua socket làm mới danh sách (ChatRealtime).
 */
type Tab = 'upcoming' | 'invites' | 'past';

const flat = (pages: { items?: RunInvitation[] }[] | undefined) => (pages ?? []).flatMap((p) => p.items ?? []);

export function RunDatesScreen({ initialNow }: { initialNow?: number } = {}) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const received = useInvitations('RECEIVED');
  const sent = useInvitations('SENT');
  const respond = useRespondInvitation();
  const cancel = useCancelInvitation();
  const openInvitation = useSocialSheets((s) => s.openInvitation);
  const accountId = useSession((s) => s.account?.id ?? null);
  const myId = useMyProfile().data?.userId ?? accountId;
  const [tab, setTab] = useState<Tab>('upcoming');
  const [now, setNow] = useState(() => initialNow ?? Date.now());
  const [cancelTarget, setCancelTarget] = useState<RunInvitation | null>(null);

  // Cập nhật mỗi 30 giây để nút "Bắt đầu" và "còn x phút" đúng giờ
  useEffect(() => {
    if (initialNow !== undefined) {
      return;
    }
    const id = setInterval(() => setNow(Date.now()), 30_000);
    return () => clearInterval(id);
  }, [initialNow]);

  const buckets = useMemo(
    () => classifyInvitations(flat(received.data?.pages), flat(sent.data?.pages), now),
    [received.data, sent.data, now],
  );
  const inviteCount = buckets.pendingReceived.length;

  const answer = async (id: number, action: 'ACCEPT' | 'DECLINE') => {
    try {
      await respond.mutateAsync({ id, action });
      toast.show(t(action === 'ACCEPT' ? 'social.invite.accepted' : 'social.invite.declined'));
    } catch (e) {
      toast.show(
        isApiError(e) && e.code === SocialError.RUN_INVITATION_NOT_PENDING
          ? e.message || t('social.invite.notPending')
          : getErrorMessage(e),
      );
    }
  };

  const doCancel = async () => {
    const id = cancelTarget?.id;
    setCancelTarget(null);
    if (id === undefined) {
      return;
    }
    try {
      await cancel.mutateAsync(id);
      toast.show(t('social.runDates.cancelled'));
    } catch (e) {
      toast.error(getErrorMessage(e));
    }
  };

  const refresh = () => {
    void received.refetch();
    void sent.refetch();
  };

  const renderUpcoming = (inv: RunInvitation) => {
    const left = untilParts(inv.scheduledAt, now);
    const canStart = canStartAppointment(inv.scheduledAt, now);
    return (
      <RunInvitationCard invitation={inv} myId={myId}>
        <View style={styles.cardFoot}>
          <Text variant="caption" testID={`until-${inv.id}`}>
            {left ? t('social.runDates.until', { hours: left.hours, minutes: left.minutes }) : ''}
          </Text>
          {/* TODO(api): chưa có trường gắn buổi chạy với lịch hẹn; chỉ mở màn chọn mục tiêu */}
          <Button
            title={t('social.runDates.start')}
            disabled={!canStart}
            onPress={() => router.push('/run/goal')}
            testID={`start-${inv.id}`}
          />
        </View>
      </RunInvitationCard>
    );
  };

  const renderInvite = (inv: RunInvitation) => {
    const mine = inv.inviter?.userId === myId;
    const id = inv.id;
    if (id === undefined) {
      return null;
    }
    return mine ? (
      <RunInvitationCard invitation={inv} myId={myId}>
        <Button
          title={t('social.runDates.cancel')}
          variant="secondary"
          onPress={() => setCancelTarget(inv)}
          testID={`cancel-${id}`}
        />
      </RunInvitationCard>
    ) : (
      <RunInvitationCard invitation={inv} myId={myId} onPress={() => openInvitation(id)}>
        <View style={styles.actions}>
          <Button
            title={t('social.invite.decline')}
            variant="secondary"
            onPress={() => void answer(id, 'DECLINE')}
            testID={`decline-${id}`}
          />
          <Button title={t('social.invite.accept')} onPress={() => void answer(id, 'ACCEPT')} testID={`accept-${id}`} />
        </View>
      </RunInvitationCard>
    );
  };

  const data: RunInvitation[] =
    tab === 'upcoming'
      ? buckets.upcoming
      : tab === 'invites'
        ? [...buckets.pendingReceived, ...buckets.pendingSent]
        : buckets.past;

  let body;
  if (received.isPending || sent.isPending) {
    body = <ActivityIndicator style={styles.loading} color={colors.primary} />;
  } else if (received.isError && sent.isError) {
    body = (
      <ErrorState
        title={t('social.runDates.loadError')}
        message={getErrorMessage(received.error)}
        actionLabel={t('common.retry')}
        onAction={refresh}
      />
    );
  } else {
    body = (
      <FlatList
        data={data}
        keyExtractor={(i) => String(i.id)}
        contentContainerStyle={styles.list}
        renderItem={({ item }) =>
          tab === 'upcoming' ? (
            renderUpcoming(item)
          ) : tab === 'invites' ? (
            renderInvite(item)
          ) : (
            <RunInvitationCard invitation={item} myId={myId} past />
          )
        }
        refreshControl={<RefreshControl refreshing={received.isRefetching || sent.isRefetching} onRefresh={refresh} />}
        onEndReached={() => {
          for (const q of [received, sent]) {
            if (q.hasNextPage && !q.isFetchingNextPage) {
              void q.fetchNextPage();
            }
          }
        }}
        ListEmptyComponent={
          <Text variant="bodySm" color={colors.muted} align="center" style={styles.empty} testID="run-dates-empty">
            {t(`social.runDates.empty.${tab}`)}
          </Text>
        }
        testID={`run-dates-${tab}`}
      />
    );
  }

  return (
    <Screen header={<Header title={t('screens.runDates')} />} padded={false} edges={['top', 'bottom']}>
      <View style={styles.tabs}>
        <Chip
          label={t('social.runDates.tab.upcoming')}
          selected={tab === 'upcoming'}
          onPress={() => setTab('upcoming')}
          testID="run-dates-tab-upcoming"
        />
        <Chip
          label={
            inviteCount > 0
              ? t('social.runDates.tab.invitesCount', { count: inviteCount })
              : t('social.runDates.tab.invites')
          }
          selected={tab === 'invites'}
          onPress={() => setTab('invites')}
          testID="run-dates-tab-invites"
        />
        <Chip
          label={t('social.runDates.tab.past')}
          selected={tab === 'past'}
          onPress={() => setTab('past')}
          testID="run-dates-tab-past"
        />
      </View>
      {body}
      <Dialog
        visible={cancelTarget !== null}
        title={t('social.runDates.cancelTitle')}
        message={t('social.runDates.cancelMessage', { name: cancelTarget?.invitee?.displayName ?? '' })}
        confirmLabel={t('social.runDates.cancel')}
        confirmVariant="danger-outline"
        cancelLabel={t('common.cancel')}
        onConfirm={() => void doCancel()}
        onCancel={() => setCancelTarget(null)}
        testID="cancel-invitation-dialog"
      />
    </Screen>
  );
}

function useStyles() {
  return StyleSheet.create({
    tabs: { flexDirection: 'row', gap: spacing.sm, paddingHorizontal: spacing.screen, paddingVertical: spacing.sm },
    list: { padding: spacing.screen, gap: spacing.md },
    loading: { marginTop: spacing.xxxl },
    empty: { marginTop: spacing.xxl },
    cardFoot: { flex: 1, flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
    actions: { flexDirection: 'row', gap: spacing.sm, justifyContent: 'flex-end', flex: 1 },
  });
}
