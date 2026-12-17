import { useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useQueryClient } from '@tanstack/react-query';
import { Button, DatePickerSheet, Input, Sheet, toast } from '@/components/ui';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { useSession } from '@/stores/session';
import { profileKeys, useUpdateProfile } from '../hooks';
import { ChangePasswordSheet } from './ChangePasswordSheet';
import { ChangeEmailSheet, ChangePhoneSheet } from './AccountSheets';
import type { MyProfile, UpdateProfileRequest } from '../types';

type Draft = { displayName: string; dateOfBirth: string; bio: string };
export function buildProfilePatch(original: Draft, draft: Draft): UpdateProfileRequest {
  const patch: UpdateProfileRequest = {};
  if (original.displayName !== draft.displayName) patch.displayName = draft.displayName.trim();
  if (original.dateOfBirth !== draft.dateOfBirth) patch.dateOfBirth = draft.dateOfBirth;
  if (original.bio !== draft.bio) patch.bio = draft.bio;
  return patch;
}

export function PersonalInfoSheet({
  visible,
  profile,
  onClose,
}: {
  visible: boolean;
  profile: MyProfile;
  onClose: () => void;
}) {
  const { t } = useTranslation();
  const update = useUpdateProfile();
  const client = useQueryClient();
  const account = useSession((state) => state.account);
  const setAccount = useSession((state) => state.setAccount);
  const initial = useMemo<Draft>(
    () => ({ displayName: profile.displayName ?? '', dateOfBirth: profile.dateOfBirth ?? '', bio: profile.bio ?? '' }),
    [profile],
  );
  const [draft, setDraft] = useState(initial);
  const [dateOpen, setDateOpen] = useState(false);
  const [phoneOpen, setPhoneOpen] = useState(false);
  const [emailOpen, setEmailOpen] = useState(false);
  const [passwordOpen, setPasswordOpen] = useState(false);
  const patch = buildProfilePatch(initial, draft);
  const age = draft.dateOfBirth ? new Date().getFullYear() - Number(draft.dateOfBirth.slice(0, 4)) : 0;
  const invalid =
    !draft.displayName.trim() ||
    draft.displayName.trim().length < 2 ||
    draft.displayName.trim().length > 100 ||
    (Boolean(draft.dateOfBirth) && (age < 10 || age > 100));
  const save = async () => {
    try {
      const saved = await update.mutateAsync(patch);
      setAccount(
        account
          ? {
              ...account,
              displayName: saved.displayName ?? draft.displayName,
              dateOfBirth: saved.dateOfBirth ?? draft.dateOfBirth,
              bio: saved.bio ?? draft.bio,
            }
          : account,
      );
      toast.show(t('profile.info.saved'));
      onClose();
    } catch (error) {
      toast.error(isApiError(error) && error.code === 3016 ? t('profile.info.noChanges') : getErrorMessage(error));
    }
  };
  return (
    <>
      <Sheet visible={visible} onClose={onClose} title={t('profile.personalInfo')}>
        <Input
          label={t('profile.info.name')}
          value={draft.displayName}
          onChangeText={(displayName) => setDraft({ ...draft, displayName })}
          maxLength={100}
        />
        <Input label={t('profile.info.email')} value={profile.email ?? ''} editable={false} />
        <Button
          title={t('profile.accountActions.changeEmail')}
          variant="secondary"
          onPress={() => setEmailOpen(true)}
        />
        <Input label={t('profile.info.phone')} value={profile.phoneNumber ?? ''} editable={false} />
        <Button
          title={t('profile.accountActions.changePhone')}
          variant="secondary"
          onPress={() => setPhoneOpen(true)}
        />
        <Button
          title={draft.dateOfBirth || t('profile.info.dateOfBirth')}
          variant="secondary"
          onPress={() => setDateOpen(true)}
        />
        <Input
          label={t('profile.info.bio')}
          value={draft.bio}
          onChangeText={(bio) => setDraft({ ...draft, bio })}
          multiline
          maxLength={500}
          hint={`${draft.bio.length}/500`}
        />
        <Button
          title={t('common.save')}
          onPress={() => void save()}
          disabled={invalid || Object.keys(patch).length === 0}
          loading={update.isPending}
        />
      </Sheet>
      <DatePickerSheet
        visible={dateOpen}
        value={draft.dateOfBirth || null}
        initial={draft.dateOfBirth || '2000-01-01'}
        minYear={new Date().getFullYear() - 100}
        maxYear={new Date().getFullYear() - 10}
        title={t('profile.info.dateOfBirth')}
        onClose={() => setDateOpen(false)}
        onConfirm={(dateOfBirth) => {
          setDraft({ ...draft, dateOfBirth });
          setDateOpen(false);
        }}
      />
      {phoneOpen ? (
        <ChangePhoneSheet
          visible
          onClose={() => setPhoneOpen(false)}
          onUpdated={() => void client.invalidateQueries({ queryKey: profileKeys.me })}
          onSetPassword={() => {
            setPhoneOpen(false);
            setPasswordOpen(true);
          }}
        />
      ) : null}
      {emailOpen ? (
        <ChangeEmailSheet
          visible
          onClose={() => setEmailOpen(false)}
          onUpdated={() => void client.invalidateQueries({ queryKey: profileKeys.me })}
          onSetPassword={() => {
            setEmailOpen(false);
            setPasswordOpen(true);
          }}
        />
      ) : null}
      {passwordOpen ? <ChangePasswordSheet visible onClose={() => setPasswordOpen(false)} /> : null}
    </>
  );
}
