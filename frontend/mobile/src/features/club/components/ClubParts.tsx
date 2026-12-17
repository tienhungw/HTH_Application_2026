import { useEffect, useMemo, useRef, useState } from 'react';
import { ActivityIndicator, Animated, FlatList, Image, PanResponder, Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Avatar, Button, Dialog, Icon, Input, Sheet, Tag, Text, toast } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage } from '@/lib/errors';
import dayjs, { APP_TIMEZONE, dateFormat, dateTimeFormat, shortDateFormat } from '@/lib/dayjs';
import { formatNumber } from '@/utils/format';
import {
  can,
  clampRange,
  clubFilterToSearchParams,
  eventLeaderboardMetric,
  eventLeaderboardRows,
  eventStatusLabel,
  eventTypeLabel,
  formatDuration,
  memberActionFlags,
  resetClubFilter,
  roleLabel,
} from '../logic';
import { useCurrentTimestamp } from '../hooks';
import type {
  ClubEvent,
  ClubFilter,
  ClubMember,
  ClubRole,
  ClubSummary,
  EventLeaderboard as EventLeaderboardData,
  EventRun,
  Invitation,
  JoinRequest,
  UserSummary,
} from '../types';

const tagTone = (tone: string) =>
  (
    ({
      primary: 'blue',
      warning: 'orange',
      success: 'green',
      primarySoft: 'purple',
      gold: 'gold',
      muted: 'dark',
      danger: 'danger',
    }) as const
  )[tone as 'primary'] ?? 'gray';

export function RoleTag({ role }: { role: ClubRole }) {
  const { t } = useTranslation();
  const info = roleLabel(role);
  return <Tag label={t(info.translationKey)} tone={tagTone(info.tone)} testID={`role-${role}`} />;
}

export function EventTypeTag({ type }: { type: ClubEvent['type'] }) {
  const { t } = useTranslation();
  const info = eventTypeLabel(type);
  return <Tag label={t(info.translationKey)} tone={tagTone(info.tone)} />;
}

export function EventStatusTag({
  event,
  now,
}: {
  event: Pick<ClubEvent, 'status' | 'startAt' | 'endAt'>;
  now?: number;
}) {
  const { t } = useTranslation();
  const clockNow = useCurrentTimestamp();
  const info = eventStatusLabel(event.status, event.startAt, event.endAt, now ?? clockNow);
  return <Tag label={t(info.translationKey)} tone={tagTone(info.tone)} />;
}

/** Thông tin thêm của CLB được gợi ý (GET /clubs/suggestions): bạn bè đã tham gia và lý do gợi ý. */
export type ClubSuggestionInfo = {
  friendCount: number;
  sampleFriends: UserSummary[];
  reason: string;
};

/**
 * Thẻ CLB: avatar, tên, dòng phụ (hình thức · thành viên · sự kiện), vai trò của mình; CLB gợi ý thì thêm avatar bạn
 * bè đã tham gia hoặc lý do gợi ý. Nút tham gia gọn bên phải; bấm vùng còn lại mở trang CLB.
 */
export function ClubCard({
  club,
  suggestion,
  onPress,
  onJoin,
  onCancelJoin,
}: {
  club: ClubSummary;
  suggestion?: ClubSuggestionInfo;
  onPress: () => void;
  onJoin: (id: string, message?: string) => Promise<unknown>;
  onCancelJoin: (id: string) => Promise<unknown>;
}) {
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const { t } = useTranslation();
  const meta = [
    t(club.visibility === 'PUBLIC' ? 'club.public' : 'club.private'),
    // Gợi ý không có số thành viên (backend chỉ trả số bạn bè): không hiện "0 thành viên" sai
    suggestion ? null : t('club.memberCount', { count: club.memberCount }),
    t('club.card.events', { count: club.publishedEventCount ?? 0 }),
  ].filter(Boolean);
  const friends = suggestion?.sampleFriends?.slice(0, 3) ?? [];
  return (
    <Pressable
      accessibilityRole="button"
      onPress={onPress}
      style={({ pressed }) => [styles.clubCard, pressed && styles.pressed]}
      testID={`club-card-${club.id}`}
    >
      <Avatar uri={club.avatarUrl} name={club.name} size={56} variant="initials" />
      <View style={styles.clubMeta}>
        <Text style={styles.clubName} numberOfLines={2}>
          {club.name}
        </Text>
        <View style={styles.metaRow}>
          <Icon name={club.visibility === 'PUBLIC' ? 'friends' : 'lock'} size={14} color={colors.muted} />
          <Text style={styles.clubSub} numberOfLines={1}>
            {meta.join(' · ')}
          </Text>
        </View>
        {suggestion ? (
          suggestion.friendCount > 0 ? (
            <View style={styles.friendRow} testID={`club-friends-${club.id}`}>
              {friends.length ? (
                <View style={[styles.friendStack, { width: 22 + (friends.length - 1) * 14 }]}>
                  {friends.map((f, i) => (
                    <View key={f.userId} style={[styles.friendRing, { left: i * 14, zIndex: 3 - i }]}>
                      <Avatar name={f.displayName} uri={f.avatarUrl} size={20} />
                    </View>
                  ))}
                </View>
              ) : null}
              <Text style={styles.friendText}>{t('club.card.friends', { count: suggestion.friendCount })}</Text>
            </View>
          ) : (
            <Text style={styles.reasonText}>
              {t(suggestion.reason === 'POPULAR' ? 'club.card.popular' : 'club.card.active')}
            </Text>
          )
        ) : club.myRole ? (
          <RoleTag role={club.myRole} />
        ) : null}
      </View>
      {/* Đã là thành viên: không cần nút, bấm thẻ là mở CLB */}
      {club.myStatus === 'MEMBER' ? null : (
        <ClubJoinButton club={club} onJoin={onJoin} onCancelJoin={onCancelJoin} onOpenClub={onPress} compact />
      )}
    </Pressable>
  );
}

const compactButton = { height: 38, minWidth: 92, paddingHorizontal: spacing.md, borderRadius: radius.pill };
const blockButton = { height: 40, alignSelf: 'stretch' as const, paddingHorizontal: spacing.sm };

export function ClubJoinButton({
  club,
  onJoin,
  onCancelJoin,
  onOpenClub,
  compact = false,
  block = false,
}: {
  club: Pick<ClubSummary, 'id' | 'visibility' | 'myStatus'>;
  onJoin: (id: string, message?: string) => Promise<unknown>;
  onCancelJoin: (id: string) => Promise<unknown>;
  onOpenClub: () => void;
  /** Nút nhỏ trong thẻ danh sách CLB. */
  compact?: boolean;
  /** Nút rộng hết thẻ (lưới CLB): đã tham gia thì nền lam nhạt kèm dấu ✓. */
  block?: boolean;
}) {
  const { t } = useTranslation();
  const [status, setStatus] = useState(club.myStatus ?? 'NONE');
  const [busy, setBusy] = useState(false);
  const [privateSheet, setPrivateSheet] = useState(false);
  const [message, setMessage] = useState('');
  const [confirmCancel, setConfirmCancel] = useState(false);
  const prevStatus = useRef(status);
  const run = async (action: 'join' | 'cancel', note?: string) => {
    prevStatus.current = status;
    setBusy(true);
    if (action === 'join') setStatus(club.visibility === 'PUBLIC' ? 'MEMBER' : 'JOIN_REQUESTED');
    else setStatus('NONE');
    try {
      if (action === 'join') await onJoin(club.id, note);
      else await onCancelJoin(club.id);
      if (action === 'join') setPrivateSheet(false);
      setConfirmCancel(false);
      setMessage('');
    } catch (error) {
      setStatus(prevStatus.current);
      toast.error(getErrorMessage(error));
    } finally {
      setBusy(false);
    }
  };
  const title =
    status === 'MEMBER'
      ? block
        ? t('club.join.joinedCheck')
        : t('club.join.joined')
      : status === 'JOIN_REQUESTED'
        ? t('club.join.requested')
        : status === 'INVITED'
          ? t('club.join.invited')
          : club.visibility === 'PUBLIC'
            ? t('club.join.join')
            : t('club.join.request');
  return (
    <>
      <Button
        title={title}
        variant={
          status === 'NONE' && club.visibility === 'PRIVATE' ? 'secondary' : status === 'NONE' ? 'primary' : 'secondary'
        }
        loading={busy}
        style={block ? blockButton : compact ? compactButton : undefined}
        onPress={() =>
          status === 'MEMBER'
            ? onOpenClub()
            : status === 'JOIN_REQUESTED'
              ? setConfirmCancel(true)
              : status === 'INVITED'
                ? setPrivateSheet(true)
                : club.visibility === 'PRIVATE'
                  ? setPrivateSheet(true)
                  : void run('join')
        }
        testID={`club-join-${club.id}`}
      />
      <Dialog
        visible={confirmCancel}
        title={t('club.join.cancelTitle')}
        message={t('club.join.cancelMessage')}
        confirmLabel={t('club.join.cancel')}
        cancelLabel={t('common.cancel')}
        onCancel={() => setConfirmCancel(false)}
        onConfirm={() => void run('cancel')}
        testID="cancel-join-dialog"
      />
      <Sheet
        visible={privateSheet}
        title={t('club.join.requestTitle')}
        onClose={() => setPrivateSheet(false)}
        testID="club-join-sheet"
      >
        <Input
          label={t('club.join.message')}
          value={message}
          onChangeText={setMessage}
          maxLength={300}
          multiline
          testID="club-join-message"
        />
        <Button
          title={t('club.join.send')}
          loading={busy}
          onPress={() => void run('join', message.trim() || undefined)}
          testID="club-join-send"
        />
      </Sheet>
    </>
  );
}

export function EventCard({ event, clubId, onPress }: { event: ClubEvent; clubId?: string; onPress: () => void }) {
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const { t } = useTranslation();
  return (
    <Pressable accessibilityRole="button" onPress={onPress} style={styles.eventCard} testID={`event-card-${event.id}`}>
      <View
        style={[
          styles.cover,
          { backgroundColor: event.type === 'DISTANCE_CHALLENGE' ? colors.primarySoft : colors.orangeSoft },
        ]}
      >
        {event.coverUrl ? (
          <Image source={{ uri: event.coverUrl }} style={styles.cover} />
        ) : (
          <Text variant="title" color={event.type === 'DISTANCE_CHALLENGE' ? colors.primaryDark : colors.orangeText}>
            {t('club.event.cover')}
          </Text>
        )}
      </View>
      <View style={styles.eventBody}>
        <View style={styles.rowWrap}>
          <EventTypeTag type={event.type} />
          <EventStatusTag event={event} />
        </View>
        <Text variant="body" weight="semibold" numberOfLines={2}>
          {event.name}
        </Text>
        <Text variant="caption">{clubId ? event.clubName || t('club.event.club') : event.clubName}</Text>
        <Text variant="caption">
          {dayjs(event.startAt).tz(APP_TIMEZONE).format(`${shortDateFormat()} HH:mm`)} –{' '}
          {dayjs(event.endAt).tz(APP_TIMEZONE).format(`${shortDateFormat()} HH:mm`)}
        </Text>
        <Text variant="caption">
          {t('club.event.participants', { count: event.participantCount })}
          {event.maxParticipants ? ` / ${event.maxParticipants}` : ''}
        </Text>
      </View>
    </Pressable>
  );
}

export function RangeSlider({
  min,
  max,
  upperBound = 5000,
  onChange,
  testID = 'range-slider',
}: {
  min: number;
  max: number;
  upperBound?: number;
  onChange: (min: number, max: number) => void;
  testID?: string;
}) {
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const [width, setWidth] = useState(1);
  const [xMin] = useState(() => new Animated.Value(min / upperBound));
  const [xMax] = useState(() => new Animated.Value(max / upperBound));
  useEffect(() => {
    xMin.setValue(min / upperBound);
    xMax.setValue(max / upperBound);
  }, [min, max, upperBound, xMin, xMax]);
  const lowPan = useMemo(
    () =>
      PanResponder.create({
        onStartShouldSetPanResponder: () => true,
        onMoveShouldSetPanResponder: () => true,
        onPanResponderMove: (_evt, gesture) => {
          const range = clampRange(min, max, 'low', min + (gesture.dx / width) * upperBound);
          xMin.setValue(range.min / upperBound);
          onChange(range.min, range.max);
        },
      }),
    [max, min, onChange, upperBound, width, xMin],
  );
  const highPan = useMemo(
    () =>
      PanResponder.create({
        onStartShouldSetPanResponder: () => true,
        onMoveShouldSetPanResponder: () => true,
        onPanResponderMove: (_evt, gesture) => {
          const range = clampRange(min, max, 'high', max + (gesture.dx / width) * upperBound);
          xMax.setValue(range.max / upperBound);
          onChange(range.min, range.max);
        },
      }),
    [max, min, onChange, upperBound, width, xMax],
  );
  const lowLeft = xMin.interpolate({ inputRange: [0, 1], outputRange: [0, width] });
  const highLeft = xMax.interpolate({ inputRange: [0, 1], outputRange: [0, width] });
  return (
    <View style={styles.sliderWrap} onLayout={(e) => setWidth(e.nativeEvent.layout.width)} testID={testID}>
      <View style={styles.sliderTrack} />
      <Animated.View
        style={[
          styles.sliderSelected,
          { left: lowLeft, right: Animated.subtract(width, Animated.multiply(xMax, width)) },
        ]}
      />
      <Animated.View style={[styles.sliderThumb, { left: lowLeft }]} {...lowPan.panHandlers} testID={`${testID}-min`} />
      <Animated.View
        style={[styles.sliderThumb, { left: highLeft }]}
        {...highPan.panHandlers}
        testID={`${testID}-max`}
      />
      <View style={styles.sliderLabels}>
        <Text variant="caption">{formatNumber(min)}</Text>
        <Text variant="caption">{formatNumber(max)}+</Text>
      </View>
    </View>
  );
}

export function ClubFilterSheet({
  visible,
  value,
  onClose,
  onApply,
}: {
  visible: boolean;
  value: Partial<ClubFilter>;
  onClose: () => void;
  onApply: (filter: Partial<ClubFilter>) => void;
}) {
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const { t } = useTranslation();
  const initial = useMemo(() => ({ min: value.minMembers ?? 0, max: value.maxMembers ?? 5000 }), [value]);
  const [min, setMin] = useState(initial.min);
  const [max, setMax] = useState(initial.max);
  const [visibility, setVisibility] = useState<'ALL' | 'PUBLIC' | 'PRIVATE'>(value.visibility ?? 'ALL');
  const [sortBy, setSortBy] = useState<ClubFilter['sortBy']>(value.sortBy ?? 'memberCount');
  const [direction, setDirection] = useState<ClubFilter['direction']>(value.direction ?? 'desc');
  const apply = () => onApply(clubFilterToSearchParams(min, max, visibility, sortBy, direction));
  const reset = () => {
    setMin(0);
    setMax(5000);
    setVisibility('ALL');
    setSortBy('memberCount');
    setDirection('desc');
    onApply(resetClubFilter());
  };
  return (
    <Sheet visible={visible} onClose={onClose} title={t('club.filter.title')} testID="club-filter-sheet">
      <Text variant="label">{t('club.filter.members', { min, max: max >= 5000 ? '5.000+' : max })}</Text>
      <RangeSlider
        min={min}
        max={max}
        onChange={(a, b) => {
          setMin(a);
          setMax(b);
        }}
      />
      <Text variant="label">{t('club.filter.visibility')}</Text>
      <OptionRow
        options={['ALL', 'PUBLIC', 'PRIVATE']}
        selected={visibility}
        labels={[t('club.filter.all'), t('club.public'), t('club.private')]}
        onSelect={(v) => setVisibility(v as typeof visibility)}
      />
      <Text variant="label">{t('club.filter.sort')}</Text>
      <OptionRow
        options={['memberCount', 'foundedAt', 'name', 'publishedEventCount']}
        selected={sortBy}
        labels={[
          t('club.filter.mostMembers'),
          t('club.filter.newest'),
          t('club.filter.name'),
          t('club.filter.mostEvents'),
        ]}
        onSelect={(v) => setSortBy(v as ClubFilter['sortBy'])}
      />
      <OptionRow
        options={['desc', 'asc']}
        selected={direction}
        labels={[t('club.filter.desc'), t('club.filter.asc')]}
        onSelect={(v) => setDirection(v as ClubFilter['direction'])}
      />
      <View style={styles.actions}>
        <Button title={t('club.filter.reset')} variant="secondary" onPress={reset} testID="club-filter-reset" />
        <Button
          title={t('club.filter.apply')}
          onPress={() => {
            apply();
            onClose();
          }}
          testID="club-filter-apply"
        />
      </View>
    </Sheet>
  );
}

export function EventDateTimeSheet({
  visible,
  title,
  date,
  time,
  onClose,
  onConfirm,
}: {
  visible: boolean;
  title: string;
  date: string;
  time: string;
  onClose: () => void;
  onConfirm: (date: string, time: string) => void;
}) {
  const { t } = useTranslation();
  const [nextDate, setNextDate] = useState(date);
  const [nextTime, setNextTime] = useState(time);
  const valid =
    /^\d{4}-\d{2}-\d{2}$/.test(nextDate) &&
    /^\d{2}:\d{2}$/.test(nextTime) &&
    Number.isFinite(new Date(`${nextDate}T${nextTime}:00+07:00`).getTime());
  return (
    <Sheet visible={visible} onClose={onClose} title={title} testID="event-datetime-sheet">
      <Input
        label={t('club.event.date')}
        value={nextDate}
        onChangeText={setNextDate}
        placeholder="yyyy-MM-dd"
        testID="event-date-input"
      />
      <Input
        label={t('club.event.time')}
        value={nextTime}
        onChangeText={setNextTime}
        placeholder="HH:mm"
        testID="event-time-input"
      />
      <Button
        title={t('social.picker.done')}
        disabled={!valid}
        onPress={() => {
          onConfirm(nextDate, nextTime);
          onClose();
        }}
        testID="event-datetime-confirm"
      />
    </Sheet>
  );
}

function OptionRow({
  options,
  selected,
  labels,
  onSelect,
}: {
  options: readonly string[];
  selected: string;
  labels: string[];
  onSelect: (v: string) => void;
}) {
  const { colors } = useTheme();
  const styles = createStyles(colors);
  return (
    <View style={styles.rowWrap}>
      {options.map((option, index) => (
        <Pressable
          key={option}
          onPress={() => onSelect(option)}
          style={[styles.option, selected === option && styles.optionSelected]}
          testID={`option-${option}`}
        >
          <Text variant="caption" color={selected === option ? colors.primaryDark : colors.ink}>
            {labels[index]}
          </Text>
        </Pressable>
      ))}
    </View>
  );
}

export function MemberRow({
  member,
  actions,
  onPress,
}: {
  member: ClubMember;
  actions?: boolean;
  onPress?: () => void;
}) {
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const { t } = useTranslation();
  return (
    <Pressable
      accessibilityRole="button"
      onPress={onPress}
      style={styles.memberRow}
      testID={`member-${member.user.userId}`}
    >
      <Avatar uri={member.user.avatarUrl} name={member.user.displayName} />
      <View style={styles.clubMeta}>
        <Text variant="body" weight="semibold">
          {member.user.displayName}
        </Text>
        <Text variant="caption">
          {t('club.memberSince', { date: dayjs(member.joinedAt).tz(APP_TIMEZONE).format(dateFormat()) })}
        </Text>
      </View>
      <RoleTag role={member.role} />
      {actions ? <Text variant="title">···</Text> : null}
    </Pressable>
  );
}

export function MemberActionsSheet({
  visible,
  actorRole,
  member,
  onClose,
  onChangeRole,
  onRemove,
  onTransfer,
}: {
  visible: boolean;
  actorRole: ClubRole | null | undefined;
  member: ClubMember | null;
  onClose: () => void;
  onChangeRole: (role: ClubRole) => void;
  onRemove: () => void;
  onTransfer: () => void;
}) {
  const { t } = useTranslation();
  if (!member) return <Sheet visible={false} onClose={onClose} />;
  const actions = memberActionFlags(actorRole, member.role);
  return (
    <Sheet visible={visible} onClose={onClose} title={member.user.displayName} testID="member-actions-sheet">
      {actions.promote ? (
        <Button
          title={t('club.members.makeCollaborator')}
          variant="secondary"
          onPress={() => onChangeRole('COLLABORATOR')}
          testID="member-promote"
        />
      ) : null}
      {actions.demote ? (
        <Button
          title={t('club.members.removeCollaborator')}
          variant="secondary"
          onPress={() => onChangeRole('MEMBER')}
          testID="member-demote"
        />
      ) : null}
      {actions.transfer ? (
        <Button title={t('club.members.transfer')} variant="secondary" onPress={onTransfer} testID="member-transfer" />
      ) : null}
      {actions.remove ? (
        <Button title={t('club.members.remove')} variant="danger-outline" onPress={onRemove} testID="member-remove" />
      ) : null}
    </Sheet>
  );
}

export function JoinRequestRow({
  request,
  onReview,
}: {
  request: JoinRequest;
  onReview: (action: 'APPROVE' | 'REJECT') => void;
}) {
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const { t } = useTranslation();
  return (
    <View style={styles.listCard}>
      <View style={styles.memberRow}>
        <Avatar uri={request.user.avatarUrl} name={request.user.displayName} />
        <View style={styles.clubMeta}>
          <Text variant="body" weight="semibold">
            {request.user.displayName}
          </Text>
          <Text variant="caption">{dayjs(request.createdAt).tz(APP_TIMEZONE).format(dateTimeFormat())}</Text>
        </View>
      </View>
      {request.message ? <Text variant="bodySm">{request.message}</Text> : null}
      <View style={styles.actions}>
        <Button title={t('club.members.reject')} variant="secondary" onPress={() => onReview('REJECT')} />
        <Button title={t('club.members.approve')} onPress={() => onReview('APPROVE')} />
      </View>
    </View>
  );
}

export function InvitationRow({
  invitation,
  onRespond,
}: {
  invitation: Invitation;
  onRespond: (action: 'ACCEPT' | 'DECLINE') => void;
}) {
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const { t } = useTranslation();
  return (
    <View style={styles.listCard}>
      <Text variant="body" weight="semibold">
        {invitation.club?.name ?? t('club.invites.unknownClub')}
      </Text>
      <Text variant="caption">
        {invitation.role === 'COLLABORATOR'
          ? t('club.invites.asCollaborator', { name: invitation.inviter?.displayName ?? '' })
          : t('club.invites.from', { name: invitation.inviter?.displayName ?? '' })}
      </Text>
      <View style={styles.actions}>
        <Button title={t('club.invites.decline')} variant="secondary" onPress={() => onRespond('DECLINE')} />
        <Button title={t('club.invites.accept')} onPress={() => onRespond('ACCEPT')} />
      </View>
    </View>
  );
}

export function MyEventRunsSheet({
  visible,
  runs,
  loading,
  onClose,
  onSelect,
}: {
  visible: boolean;
  runs: EventRun[];
  loading: boolean;
  onClose: () => void;
  onSelect: (runId: string) => void;
}) {
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const { t } = useTranslation();
  return (
    <Sheet visible={visible} onClose={onClose} title={t('club.event.myRuns')} testID="my-event-runs-sheet">
      {loading ? (
        <ActivityIndicator color={colors.primary} />
      ) : (
        <FlatList
          data={runs}
          keyExtractor={(r) => r.runId}
          renderItem={({ item }) => (
            <Pressable onPress={() => onSelect(item.runId)} style={styles.listCard}>
              <Text variant="body" weight="semibold">
                {dayjs(item.startedAt).tz(APP_TIMEZONE).format(dateTimeFormat())}
              </Text>
              <Text variant="caption">
                {(item.distanceMeters / 1000).toFixed(1)} km · {formatDuration(item.durationSeconds)}
              </Text>
            </Pressable>
          )}
          ListEmptyComponent={<Text variant="caption">{t('club.event.noRuns')}</Text>}
        />
      )}
    </Sheet>
  );
}

export function EventLeaderboard({
  board,
  myUserId,
  onLoadMore,
}: {
  board: EventLeaderboardData;
  myUserId?: string;
  onLoadMore?: () => void;
}) {
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const { t } = useTranslation();
  const entries = board.entries.items ?? [];
  const visible = eventLeaderboardRows(entries, board.me, myUserId);
  return (
    <FlatList
      data={visible}
      keyExtractor={(row, index) => row.user.userId || String(index)}
      onEndReached={onLoadMore}
      renderItem={({ item }) => {
        const mine = item.user.userId === myUserId;
        return (
          <View style={[styles.memberRow, mine && styles.mineRow]} testID={`event-rank-${item.user.userId}`}>
            <Text
              variant="body"
              weight="bold"
              style={[
                styles.rank,
                item.rank === 1
                  ? styles.goldRank
                  : item.rank === 2
                    ? styles.silverRank
                    : item.rank === 3
                      ? styles.bronzeRank
                      : null,
              ]}
            >
              {item.rank ?? '—'}
            </Text>
            <Avatar uri={item.user.avatarUrl} name={item.user.displayName} />
            <View style={styles.clubMeta}>
              <View style={styles.rowWrap}>
                <Text variant="body" weight={mine ? 'bold' : 'semibold'}>
                  {mine ? t('club.event.you') : item.user.displayName}
                </Text>
                {item.flagged ? (
                  <Text accessibilityLabel={t('club.event.flagged')} testID={`flag-${item.user.userId}`}>
                    ⚑
                  </Text>
                ) : null}
              </View>
              <Text variant="caption">{t('club.event.runCount', { count: item.runCount })}</Text>
            </View>
            <Text variant="body" weight="bold" color={mine ? colors.primaryDark : colors.ink}>
              {eventLeaderboardMetric(board.type, item)}
            </Text>
          </View>
        );
      }}
      ListEmptyComponent={<Text variant="caption">{t('club.event.emptyBoard')}</Text>}
      testID="event-leaderboard"
    />
  );
}

export const memberCanSeeAction = (role: ClubRole | null | undefined, action: Parameters<typeof can>[1]) =>
  can(role, action);

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    clubCard: {
      flexDirection: 'row',
      gap: spacing.md,
      alignItems: 'center',
      padding: spacing.md + spacing.xxs,
      backgroundColor: colors.surface,
      borderRadius: radius.cardLg,
      borderWidth: sizes.border,
      borderColor: colors.line,
      marginBottom: spacing.md,
    },
    pressed: { opacity: 0.85 },
    clubMeta: { flex: 1, gap: spacing.xs },
    clubName: { fontFamily: fonts.semibold, fontSize: fontSizes.lg, lineHeight: fontSizes.lg * 1.3, color: colors.ink },
    metaRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.xs },
    clubSub: { flexShrink: 1, fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    friendRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    friendStack: { height: 22 },
    friendRing: {
      position: 'absolute',
      top: 0,
      borderRadius: radius.pill,
      borderWidth: 1,
      borderColor: colors.surface,
    },
    friendText: { fontFamily: fonts.medium, fontSize: fontSizes.sm, color: colors.primary },
    reasonText: { fontFamily: fonts.medium, fontSize: fontSizes.sm, color: colors.success },
    rowWrap: { flexDirection: 'row', gap: spacing.xs, alignItems: 'center', flexWrap: 'wrap' },
    eventCard: {
      backgroundColor: colors.surface,
      borderRadius: radius.card,
      overflow: 'hidden',
      marginBottom: spacing.md,
    },
    cover: { minHeight: 84, alignItems: 'center', justifyContent: 'center' },
    eventBody: { padding: spacing.md, gap: spacing.xs },
    sliderWrap: { height: 48, justifyContent: 'center', marginHorizontal: spacing.md },
    sliderTrack: { height: 4, backgroundColor: colors.line, borderRadius: radius.pill },
    sliderSelected: { position: 'absolute', height: 4, backgroundColor: colors.primary },
    sliderThumb: {
      position: 'absolute',
      top: 8,
      width: 28,
      height: 28,
      marginLeft: -14,
      borderRadius: radius.pill,
      backgroundColor: colors.surface,
      borderColor: colors.primary,
      borderWidth: 2,
    },
    sliderLabels: {
      position: 'absolute',
      top: 34,
      width: '100%',
      flexDirection: 'row',
      justifyContent: 'space-between',
    },
    option: {
      paddingHorizontal: spacing.sm,
      paddingVertical: spacing.xs,
      borderRadius: radius.pill,
      borderWidth: sizes.border,
      borderColor: colors.inputBorder,
    },
    optionSelected: { backgroundColor: colors.primarySoft, borderColor: colors.primary },
    actions: { flexDirection: 'row', gap: spacing.sm, justifyContent: 'space-between' },
    memberRow: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      padding: spacing.md,
      backgroundColor: colors.surface,
      borderRadius: radius.card,
      marginBottom: spacing.xs,
    },
    listCard: {
      padding: spacing.md,
      gap: spacing.sm,
      backgroundColor: colors.surface,
      borderRadius: radius.card,
      marginBottom: spacing.sm,
    },
    mineRow: { backgroundColor: colors.primarySoft, borderWidth: sizes.borderStrong, borderColor: colors.primary },
    rank: { width: 28, textAlign: 'center' },
    goldRank: { color: colors.goldText, backgroundColor: colors.warnSoft, borderRadius: radius.pill },
    silverRank: { color: colors.ink, backgroundColor: colors.paper, borderRadius: radius.pill },
    bronzeRank: { color: colors.orangeText, backgroundColor: colors.orangeSoft, borderRadius: radius.pill },
  });
