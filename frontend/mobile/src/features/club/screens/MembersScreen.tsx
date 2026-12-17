import { useMemo, useState } from 'react';
import { ActivityIndicator, FlatList, Pressable, StyleSheet, View } from 'react-native';
import { router, useLocalSearchParams } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { Button, Chip, Dialog, ErrorState, Screen, Text, toast } from '@/components/ui';
import { spacing } from '@/constants/theme';
import { FriendPickerSheet } from '@/features/social';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { clubApi } from '../api';
import { memberActionFlags } from '../logic';
import { JoinRequestRow, MemberActionsSheet, MemberRow } from '../components/ClubParts';
import { useClubDetail, useClubInvitations, useClubMembers, useClubMutation, useJoinRequests } from '../hooks';
import type { ClubMember, ClubRole } from '../types';
import { useTheme } from '@/hooks/useTheme';

type Tab = 'members' | 'requests' | 'invitations';
export function MembersScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const { clubId = '' } = useLocalSearchParams<{ clubId: string }>();
  const [tab, setTab] = useState<Tab>('members');
  const [actionsOpen, setActionsOpen] = useState(false);
  const [selected, setSelected] = useState<ClubMember | null>(null);
  const [inviteOpen, setInviteOpen] = useState(false);
  const [confirm, setConfirm] = useState<'remove' | 'transfer' | null>(null);
  const club = useClubDetail(clubId);
  const role = club.data?.myRole;
  const members = useClubMembers(clubId);
  const requests = useJoinRequests(clubId, role === 'LEADER' || role === 'COLLABORATOR');
  const invitations = useClubInvitations(
    clubId,
    tab === 'invitations' && (role === 'LEADER' || role === 'COLLABORATOR'),
  );
  const changeRole = useClubMutation(
    ({ userId, next }: { userId: string; next: ClubRole }) => clubApi.changeRole(clubId, userId, next),
    clubId,
  );
  const removeMember = useClubMutation((userId: string) => clubApi.removeMember(clubId, userId), clubId);
  const transfer = useClubMutation((userId: string) => clubApi.transferLeadership(clubId, userId), clubId);
  const review = useClubMutation(
    ({ id, action }: { id: number; action: 'APPROVE' | 'REJECT' }) => clubApi.reviewJoinRequest(clubId, id, action),
    clubId,
  );
  const invite = useClubMutation((userId: string) => clubApi.invite(clubId, userId), clubId);
  const revoke = useClubMutation((id: number) => clubApi.revokeInvitation(clubId, id), clubId);
  const memberList = useMemo(() => members.data?.pages.flatMap((page) => page.items ?? []) ?? [], [members.data]);
  const requestList = useMemo(() => requests.data?.pages.flatMap((page) => page.items ?? []) ?? [], [requests.data]);
  const invitationList = useMemo(
    () => invitations.data?.pages.flatMap((page) => page.items ?? []) ?? [],
    [invitations.data],
  );
  const canManage = role === 'LEADER' || role === 'COLLABORATOR';
  const error = tab === 'members' ? members.error : tab === 'requests' ? requests.error : invitations.error;
  const pending =
    tab === 'members' ? members.isPending : tab === 'requests' ? requests.isPending : invitations.isPending;
  const rows = tab === 'members' ? memberList : tab === 'requests' ? requestList : invitationList;
  const query = tab === 'members' ? members : tab === 'requests' ? requests : invitations;
  const loadMore = () => {
    if (query.hasNextPage && !query.isFetchingNextPage) void query.fetchNextPage();
  };
  const openActions = (member: ClubMember) => {
    setSelected(member);
    setActionsOpen(true);
  };
  const handleInvite = (friends: { user?: { userId?: string; displayName?: string } }[]) => {
    friends.forEach((friend) => {
      const id = friend.user?.userId;
      if (!id) return;
      invite.mutate(id, {
        onError: (e) => toast.error(getErrorMessage(e)),
        onSuccess: () => toast.show(t('club.invites.sent', { name: friend.user?.displayName ?? '' })),
      });
    });
  };

  if (club.isPending)
    return (
      <Screen>
        <ActivityIndicator color={colors.primary} />
      </Screen>
    );
  if (club.isError)
    return (
      <Screen>
        <ErrorState
          title={t('club.loadError')}
          message={getErrorMessage(club.error)}
          actionLabel={t('common.retry')}
          onAction={() => void club.refetch()}
        />
      </Screen>
    );

  return (
    <Screen title={club.data?.name ?? t('club.members.title')} testID="club-members-screen">
      <View style={styles.topline}>
        <View style={styles.tabs}>
          <Chip
            label={t('club.members.tab', { count: club.data?.memberCount ?? memberList.length })}
            selected={tab === 'members'}
            onPress={() => setTab('members')}
            testID="members-tab-list"
          />
          {canManage ? (
            <Chip
              label={t('club.members.requestsTab', {
                count:
                  requests.data?.pages.flatMap((page) => page.items ?? []).filter((item) => item.status === 'PENDING')
                    .length ?? 0,
              })}
              selected={tab === 'requests'}
              onPress={() => setTab('requests')}
              testID="members-tab-requests"
            />
          ) : null}
          {canManage ? (
            <Chip
              label={t('club.members.invitationsTab')}
              selected={tab === 'invitations'}
              onPress={() => setTab('invitations')}
              testID="members-tab-invitations"
            />
          ) : null}
        </View>
        {canManage && tab === 'members' ? (
          <Button title={t('club.members.invite')} onPress={() => setInviteOpen(true)} testID="club-invite-open" />
        ) : null}
      </View>
      {pending ? (
        <ActivityIndicator style={styles.loading} color={colors.primary} />
      ) : error ? (
        <ErrorState
          title={t('club.loadError')}
          message={getErrorMessage(error)}
          actionLabel={t('common.retry')}
          onAction={() => void query.refetch()}
        />
      ) : (
        <FlatList
          data={rows}
          keyExtractor={(item: any) => String(item.memberId ?? item.id)}
          onEndReached={loadMore}
          onEndReachedThreshold={0.4}
          renderItem={({ item }: { item: any }) =>
            tab === 'members' ? (
              <View style={styles.memberLine}>
                <View style={styles.memberMain}>
                  <MemberRow
                    member={item as ClubMember}
                    onPress={() =>
                      router.push({ pathname: '/social/friend/[userId]', params: { userId: item.user.userId } })
                    }
                  />
                </View>
                {Object.values(memberActionFlags(role, (item as ClubMember).role)).some(Boolean) ? (
                  <Pressable
                    accessibilityRole="button"
                    accessibilityLabel={t('club.members.actions')}
                    onPress={() => openActions(item as ClubMember)}
                    style={styles.more}
                    testID={`member-actions-${item.user.userId}`}
                  >
                    <Text variant="title">···</Text>
                  </Pressable>
                ) : null}
              </View>
            ) : tab === 'requests' ? (
              <JoinRequestRow
                request={item}
                onReview={(action) =>
                  review.mutate(
                    { id: item.id, action },
                    {
                      onError: (e) =>
                        toast.error(isApiError(e) && e.code === 5011 ? t('club.members.full') : getErrorMessage(e)),
                    },
                  )
                }
              />
            ) : (
              <View style={styles.invitation}>
                <Text variant="body" weight="semibold">
                  {item.invitee?.displayName ?? ''}
                </Text>
                <Text variant="caption">{t('club.invites.status', { status: item.status })}</Text>
                {item.status === 'PENDING' ? (
                  <Button
                    title={t('club.invites.revoke')}
                    variant="secondary"
                    onPress={() => revoke.mutate(item.id, { onError: (e) => toast.error(getErrorMessage(e)) })}
                  />
                ) : null}
              </View>
            )
          }
          ListEmptyComponent={
            <Text variant="bodySm" align="center" style={styles.empty}>
              {t(
                tab === 'members'
                  ? 'club.members.empty'
                  : tab === 'requests'
                    ? 'club.members.noRequests'
                    : 'club.invites.noInvites',
              )}
            </Text>
          }
          testID={`club-${tab}-list`}
        />
      )}
      <MemberActionsSheet
        visible={actionsOpen}
        actorRole={role}
        member={selected}
        onClose={() => setActionsOpen(false)}
        onChangeRole={(next) => {
          if (selected)
            changeRole.mutate(
              { userId: selected.user.userId, next },
              {
                onSuccess: () => setActionsOpen(false),
                onError: (e) =>
                  toast.error(isApiError(e) && e.code === 5004 ? t('club.permissionDenied') : getErrorMessage(e)),
              },
            );
        }}
        onRemove={() => setConfirm('remove')}
        onTransfer={() => setConfirm('transfer')}
      />
      <Dialog
        visible={confirm === 'remove'}
        title={t('club.members.removeTitle')}
        message={t('club.members.removeConfirm', { name: selected?.user.displayName ?? '' })}
        confirmLabel={t('club.members.remove')}
        cancelLabel={t('common.cancel')}
        confirmVariant="danger-outline"
        onCancel={() => setConfirm(null)}
        onConfirm={() => {
          if (selected)
            removeMember.mutate(selected.user.userId, {
              onSuccess: () => {
                setConfirm(null);
                setActionsOpen(false);
              },
              onError: (e) => toast.error(getErrorMessage(e)),
            });
        }}
        testID="remove-member-dialog"
      />
      <Dialog
        visible={confirm === 'transfer'}
        title={t('club.members.transferTitle')}
        message={t('club.members.transferConfirm', { name: selected?.user.displayName ?? '' })}
        confirmLabel={t('club.members.transfer')}
        cancelLabel={t('common.cancel')}
        onCancel={() => setConfirm(null)}
        onConfirm={() => {
          if (selected)
            transfer.mutate(selected.user.userId, {
              onSuccess: () => {
                setConfirm(null);
                setActionsOpen(false);
                toast.show(t('club.members.transferred'));
              },
              onError: (e) => toast.error(getErrorMessage(e)),
            });
        }}
        testID="transfer-leadership-dialog"
      />
      <FriendPickerSheet
        visible={inviteOpen}
        onClose={() => setInviteOpen(false)}
        onPick={() => undefined}
        multiple
        onPickMany={handleInvite}
        busy={invite.isPending}
      />
    </Screen>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    topline: { gap: spacing.sm, marginBottom: spacing.md },
    tabs: { flexDirection: 'row', gap: spacing.xs },
    loading: { marginTop: spacing.xxl },
    memberLine: { flexDirection: 'row', alignItems: 'center' },
    memberMain: { flex: 1 },
    more: { padding: spacing.sm },
    invitation: {
      padding: spacing.md,
      gap: spacing.sm,
      backgroundColor: colors.surface,
      borderRadius: 14,
      marginBottom: spacing.sm,
    },
    empty: { padding: spacing.xxl },
  });
}
