import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useQueryClient } from '@tanstack/react-query';
import { usePreventRemove } from 'expo-router';
import { Button, Dialog, ErrorState, Screen, Text, toast } from '@/components/ui';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { profileKeys, useMedicalConditions, useMyProfile, useUpdateHealth } from '../hooks';
import { estimatedAlertThreshold } from '@/utils/age';
import { HealthForm } from '../components/HealthForm';
import {
  buildHealthRequest,
  draftHasHeartCondition,
  healthDraftFromProfile,
  hasErrors,
  validateHealth,
} from '../schemas';
import type { HealthDraft, HealthField, MyProfile } from '../types';

export function HealthScreen() {
  const { t } = useTranslation();
  const profile = useMyProfile();
  if (profile.isError)
    return (
      <Screen title={t('profile.health.title')}>
        <ErrorState
          title={t('common.loadError')}
          message={getErrorMessage(profile.error)}
          actionLabel={t('common.retry')}
          onAction={() => void profile.refetch()}
        />
      </Screen>
    );
  if (!profile.data) return <Screen title={t('profile.health.title')} />;
  return <HealthEditor key={profile.data.userId} profile={profile.data} />;
}

function HealthEditor({ profile }: { profile: MyProfile }) {
  const { t } = useTranslation();
  const client = useQueryClient();
  const conditions = useMedicalConditions();
  const update = useUpdateHealth();
  const [initial, setInitial] = useState(() => healthDraftFromProfile(profile.health));
  const [draft, setDraft] = useState<HealthDraft>(initial);
  const [touched, setTouched] = useState<Partial<Record<HealthField, boolean>>>({});
  const [leaveAction, setLeaveAction] = useState<(() => void) | null>(null);
  const [discarding, setDiscarding] = useState(false);
  const validation = validateHealth(draft);
  const errors = Object.fromEntries(
    (Object.keys(validation) as HealthField[])
      .filter((field) => touched[field])
      .map((field) => [field, validation[field]]),
  );
  const dirty = JSON.stringify(draft) !== JSON.stringify(initial);
  usePreventRemove(dirty && !discarding, ({ repeat }) => {
    setLeaveAction(() => repeat);
  });
  const save = async () => {
    try {
      await update.mutateAsync(buildHealthRequest(draft));
      setInitial(draft);
      toast.show(t('profile.health.saved'));
    } catch (error) {
      if (isApiError(error) && error.code === 3017) {
        await client.invalidateQueries({ queryKey: profileKeys.me });
        toast.error(getErrorMessage(error));
      } else if (isApiError(error) && (error.code === 3004 || error.code === 3005)) {
        setTouched((state) => ({ ...state, conditions: true }));
      } else toast.error(getErrorMessage(error));
    }
  };
  return (
    <Screen
      title={t('profile.health.title')}
      scroll
      footer={
        <Button
          title={t('common.save')}
          size="lg"
          disabled={!dirty || hasErrors(validation)}
          loading={update.isPending}
          onPress={() => void save()}
          testID="health-save"
        />
      }
    >
      <Text variant="caption">{t('profile.health.locked')}</Text>
      <HealthForm
        value={draft}
        onChange={setDraft}
        errors={errors}
        onBlurField={(field) => setTouched((state) => ({ ...state, [field]: true }))}
        conditions={conditions.data ?? []}
        conditionsLoading={conditions.isPending}
        conditionsError={conditions.isError ? getErrorMessage(conditions.error) : null}
        onRetryConditions={() => void conditions.refetch()}
        genderLocked
        estimatedHr={estimatedAlertThreshold(profile.age, draftHasHeartCondition(draft))}
      />
      {draft.hrThreshold ? (
        <Button
          title={t('profile.health.clearThreshold')}
          variant="secondary"
          onPress={() => setDraft({ ...draft, hrThreshold: '' })}
          testID="health-clear-threshold"
        />
      ) : null}
      <Dialog
        visible={leaveAction !== null}
        title={t('profile.health.leaveTitle')}
        message={t('profile.health.leaveMessage')}
        confirmLabel={t('profile.health.discard')}
        cancelLabel={t('common.cancel')}
        onCancel={() => setLeaveAction(null)}
        onConfirm={() => {
          const action = leaveAction;
          setDraft(initial);
          setDiscarding(true);
          setLeaveAction(null);
          requestAnimationFrame(() => action?.());
        }}
      />
    </Screen>
  );
}
