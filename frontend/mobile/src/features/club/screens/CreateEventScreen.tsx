import { useState } from 'react';
import { ActivityIndicator, Image, Pressable, StyleSheet, View } from 'react-native';
import { router, useLocalSearchParams } from 'expo-router';
import { launchImageLibraryAsync } from 'expo-image-picker';
import { useTranslation } from 'react-i18next';
import { Button, ErrorState, Input, Screen, Text, toast } from '@/components/ui';
import { spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { useSession } from '@/stores/session';
import { vnDateString, vnHourMinute } from '@/utils/vnTime';
import { clubApi } from '../api';
import { EventDateTimeSheet, EventTypeTag } from '../components/ClubParts';
import { can, eventInputToPayload } from '../logic';
import { useClubDetail, useClubEvent, useClubMutation, useClubUpload } from '../hooks';
import type { ClubEvent, ClubEventType } from '../types';

type EventPayload = NonNullable<ReturnType<typeof eventInputToPayload>['payload']>;
const localDateTime = (date: string, time: string) => `${date}T${time}:00+07:00`;

export function CreateEventScreen() {
  const { colors } = useTheme();
  const { t } = useTranslation();
  const { clubId = '', eventId = '' } = useLocalSearchParams<{ clubId: string; eventId?: string }>();
  const accountId = useSession((state) => state.account?.id);
  const club = useClubDetail(clubId);
  const existing = useClubEvent(clubId, eventId);
  const upload = useClubUpload('EVENT_COVER', clubId);
  const create = useClubMutation((body: EventPayload) => clubApi.createEvent(clubId, body), clubId);
  const update = useClubMutation((body: EventPayload) => clubApi.updateEvent(clubId, eventId, body), clubId);
  const event = existing.data;
  const editing = !!eventId;
  const isEditable =
    !!event &&
    event.status === 'PENDING_APPROVAL' &&
    (club.data?.myRole === 'LEADER' || (club.data?.myRole === 'COLLABORATOR' && event.creator?.userId === accountId));

  if (club.isPending || (editing && existing.isPending))
    return (
      <Screen>
        <ActivityIndicator color={colors.primary} />
      </Screen>
    );
  if (club.isError || (editing && existing.isError))
    return (
      <Screen>
        <ErrorState
          title={t('club.event.loadError')}
          message={getErrorMessage(club.error ?? existing.error)}
          actionLabel={t('common.retry')}
          onAction={() => {
            void club.refetch();
            void existing.refetch();
          }}
        />
      </Screen>
    );
  if (!can(club.data?.myRole, 'CREATE_EVENT'))
    return (
      <Screen>
        <ErrorState
          title={t('club.permissionDenied')}
          secondaryLabel={t('common.back')}
          onSecondary={() => router.back()}
        />
      </Screen>
    );
  if (editing && (!isEditable || !event))
    return (
      <Screen>
        <ErrorState
          title={t('club.event.notEditable')}
          secondaryLabel={t('common.back')}
          onSecondary={() => router.back()}
        />
      </Screen>
    );

  return (
    <CreateEventForm
      key={event?.id ?? 'new'}
      clubId={clubId}
      event={event}
      saving={create.isPending || update.isPending || upload.isPending}
      onUpload={(uri) => upload.mutateAsync(uri)}
      onSave={(payload) => (editing ? update.mutateAsync(payload) : create.mutateAsync(payload))}
    />
  );
}

function CreateEventForm({
  clubId,
  event,
  saving,
  onUpload,
  onSave,
}: {
  clubId: string;
  event?: ClubEvent;
  saving: boolean;
  onUpload: (uri: string) => Promise<{ publicId: string; secureUrl: string }>;
  onSave: (payload: EventPayload) => Promise<ClubEvent>;
}) {
  const { colors } = useTheme();
  const styles = useStyles();
  const { t } = useTranslation();
  const [name, setName] = useState(event?.name ?? '');
  const [description, setDescription] = useState(event?.description ?? '');
  const [type, setType] = useState<ClubEventType>(event?.type ?? 'DISTANCE_CHALLENGE');
  const [targetKm, setTargetKm] = useState(
    event?.targetDistanceMeters ? String(event.targetDistanceMeters / 1000) : '',
  );
  const [maxParticipants, setMaxParticipants] = useState(event?.maxParticipants ? String(event.maxParticipants) : '');
  const [startDate, setStartDate] = useState(event ? vnDateString(event.startAt) : '');
  const [startTime, setStartTime] = useState(event ? vnHourMinute(event.startAt) : '');
  const [endDate, setEndDate] = useState(event ? vnDateString(event.endAt) : '');
  const [endTime, setEndTime] = useState(event ? vnHourMinute(event.endAt) : '');
  const [cover, setCover] = useState<{ uri: string; publicId?: string; url?: string } | null>(null);
  const [removeExistingCover, setRemoveExistingCover] = useState(false);
  const [picker, setPicker] = useState<'start' | 'end' | null>(null);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [sent, setSent] = useState(false);

  const pickCover = async () => {
    const result = await launchImageLibraryAsync({
      mediaTypes: ['images'],
      allowsEditing: true,
      aspect: [1, 1],
      quality: 0.82,
    });
    if (!result.canceled && result.assets[0]) {
      setCover({ uri: result.assets[0].uri });
      setRemoveExistingCover(false);
    }
  };
  const submit = async () => {
    const result = eventInputToPayload({
      name,
      description,
      type,
      targetKm,
      startAt: localDateTime(startDate, startTime),
      endAt: localDateTime(endDate, endTime),
      maxParticipants,
      coverPublicId: cover?.publicId,
      coverUrl: cover?.url,
    });
    const nextErrors = { ...result.errors };
    if (name.trim().length < 5 || name.trim().length > 150) nextErrors.name = 'required';
    if (description.trim().length < 10 || description.trim().length > 2000) nextErrors.description = 'required';
    if (event?.coverUrl && !cover && !removeExistingCover) nextErrors.cover = 'replace';
    if (
      maxParticipants &&
      (!Number.isInteger(Number(maxParticipants)) || Number(maxParticipants) < 2 || Number(maxParticipants) > 1000)
    )
      nextErrors.maxParticipants = 'invalid';
    setErrors(nextErrors);
    if (!result.payload || Object.keys(nextErrors).length) return;
    try {
      let media = cover?.publicId ? { publicId: cover.publicId, secureUrl: cover.url ?? '' } : undefined;
      if (cover && !cover.publicId) media = await onUpload(cover.uri);
      const payload = {
        ...result.payload,
        ...(media ? { coverPublicId: media.publicId, coverUrl: media.secureUrl } : {}),
      };
      const saved = await onSave(payload);
      setSent(true);
      if (saved.status === 'PUBLISHED')
        router.replace({ pathname: '/(tabs)/clubs/events/[eventId]', params: { eventId: saved.id, clubId } });
    } catch (error) {
      if (isApiError(error) && error.code === 5040) setErrors((prev) => ({ ...prev, time: 'invalid' }));
      else if (isApiError(error) && error.code === 5041) setErrors((prev) => ({ ...prev, targetKm: 'invalid' }));
      else toast.error(isApiError(error) && error.code === 5033 ? t('club.event.notEditable') : getErrorMessage(error));
    }
  };

  return (
    <Screen title={t(event ? 'club.event.editTitle' : 'club.event.createTitle')} scroll testID="create-event-screen">
      {sent ? (
        <View style={styles.success}>
          <Text variant="h2">{t('club.event.submitted')}</Text>
          <Text variant="bodySm">{t('club.event.awaitingApproval')}</Text>
          <Button
            title={t('common.done')}
            onPress={() => router.replace({ pathname: '/(tabs)/clubs/[clubId]', params: { clubId } })}
            testID="event-submit-done"
          />
        </View>
      ) : (
        <View style={styles.form}>
          <Pressable
            accessibilityRole="button"
            onPress={() => void pickCover()}
            style={styles.coverPick}
            testID="event-cover-pick"
          >
            {cover ? (
              <Image source={{ uri: cover.uri }} style={styles.cover} />
            ) : event?.coverUrl && !removeExistingCover ? (
              <Image source={{ uri: event.coverUrl }} style={styles.cover} />
            ) : (
              <Text variant="body" color={colors.primaryDark}>
                {t('club.event.chooseCover')}
              </Text>
            )}
          </Pressable>
          {event?.coverUrl ? (
            <Button
              title={t(removeExistingCover ? 'club.event.coverRemoved' : 'club.event.removeCover')}
              variant="secondary"
              onPress={() => {
                setCover(null);
                setRemoveExistingCover(true);
              }}
              testID="event-cover-remove"
            />
          ) : null}
          {errors.cover ? (
            <Text variant="caption" color={colors.dangerText}>
              {t('club.event.replaceCoverRequired')}
            </Text>
          ) : null}
          <Input
            label={t('club.event.name')}
            value={name}
            onChangeText={setName}
            maxLength={150}
            error={errors.name ? t('club.event.invalidName') : undefined}
            testID="event-name"
          />
          <Text variant="label">{t('club.event.type')}</Text>
          <View style={styles.typeRow}>
            <Pressable
              onPress={() => setType('DISTANCE_CHALLENGE')}
              style={[styles.typeCard, type === 'DISTANCE_CHALLENGE' && styles.typeSelected]}
              testID="event-type-distance"
            >
              <EventTypeTag type="DISTANCE_CHALLENGE" />
              <Text variant="caption">{t('club.event.distanceDescription')}</Text>
            </Pressable>
            <Pressable
              onPress={() => setType('FASTEST_TIME')}
              style={[styles.typeCard, type === 'FASTEST_TIME' && styles.typeSelected]}
              testID="event-type-fastest"
            >
              <EventTypeTag type="FASTEST_TIME" />
              <Text variant="caption">{t('club.event.fastestDescription')}</Text>
            </Pressable>
          </View>
          {type === 'FASTEST_TIME' ? (
            <Input
              label={t('club.event.targetKm')}
              value={targetKm}
              onChangeText={setTargetKm}
              keyboardType="decimal-pad"
              unit="km"
              error={errors.targetKm ? t('club.event.invalidKm') : undefined}
              testID="event-target-km"
            />
          ) : null}
          <Button
            title={startDate ? `${t('club.event.start')}: ${startDate} ${startTime}` : t('club.event.pickStart')}
            variant="secondary"
            onPress={() => setPicker('start')}
            testID="event-pick-start"
          />
          <Button
            title={endDate ? `${t('club.event.end')}: ${endDate} ${endTime}` : t('club.event.pickEnd')}
            variant="secondary"
            onPress={() => setPicker('end')}
            testID="event-pick-end"
          />
          {errors.time ? (
            <Text variant="caption" color={colors.dangerText}>
              {t('club.event.invalidTime')}
            </Text>
          ) : null}
          <Input
            label={t('club.event.maxParticipants')}
            value={maxParticipants}
            onChangeText={setMaxParticipants}
            keyboardType="number-pad"
            error={errors.maxParticipants ? t('club.event.invalidMax') : undefined}
            testID="event-max-participants"
          />
          <Input
            label={t('club.event.description')}
            value={description}
            onChangeText={setDescription}
            multiline
            maxLength={2000}
            hint={`${description.length}/2000`}
            error={errors.description ? t('club.event.invalidDescription') : undefined}
            testID="event-description"
          />
          <Button
            title={t('club.event.submit')}
            size="lg"
            loading={saving}
            onPress={() => void submit()}
            testID="event-submit"
          />
        </View>
      )}
      <EventDateTimeSheet
        visible={picker === 'start'}
        title={t('club.event.pickStart')}
        date={startDate}
        time={startTime}
        onClose={() => setPicker(null)}
        onConfirm={(date, time) => {
          setStartDate(date);
          setStartTime(time);
        }}
      />
      <EventDateTimeSheet
        visible={picker === 'end'}
        title={t('club.event.pickEnd')}
        date={endDate}
        time={endTime}
        onClose={() => setPicker(null)}
        onConfirm={(date, time) => {
          setEndDate(date);
          setEndTime(time);
        }}
      />
    </Screen>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    form: { gap: spacing.md },
    coverPick: {
      height: 100,
      borderWidth: 1,
      borderStyle: 'dashed',
      borderColor: colors.primary,
      backgroundColor: colors.primarySoft,
      borderRadius: 16,
      alignItems: 'center',
      justifyContent: 'center',
      overflow: 'hidden',
    },
    cover: { width: '100%', height: '100%' },
    typeRow: { gap: spacing.sm },
    typeCard: { backgroundColor: colors.surface, borderRadius: 14, padding: spacing.md, gap: spacing.sm },
    typeSelected: { borderColor: colors.primary, borderWidth: 2 },
    success: { gap: spacing.md, padding: spacing.lg },
  });
}
