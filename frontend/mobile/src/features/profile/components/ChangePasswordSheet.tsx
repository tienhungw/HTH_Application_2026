import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Button, Input, Sheet, toast } from '@/components/ui';
import { isStrongPassword, passwordIssue, useChangePassword } from '@/features/auth';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { useSession } from '@/stores/session';
import type { ChangePasswordRequest } from '@/features/auth';

export const buildChangePasswordRequest = (
  hasPassword: boolean,
  currentPassword: string,
  newPassword: string,
  confirmNewPassword: string,
): ChangePasswordRequest => ({
  ...(hasPassword ? { currentPassword } : {}),
  newPassword,
  confirmNewPassword,
});

export function ChangePasswordSheet({ visible, onClose }: { visible: boolean; onClose: () => void }) {
  const { t } = useTranslation();
  const account = useSession((state) => state.account);
  const changePassword = useChangePassword();
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmNewPassword, setConfirmNewPassword] = useState('');
  const [currentError, setCurrentError] = useState<string | undefined>();
  const [newTouched, setNewTouched] = useState(false);
  const [saving, setSaving] = useState(false);
  const hasPassword = account?.hasPassword ?? true;
  const mismatch = confirmNewPassword.length > 0 && confirmNewPassword !== newPassword;
  const close = () => {
    setCurrentPassword('');
    setNewPassword('');
    setConfirmNewPassword('');
    setCurrentError(undefined);
    setNewTouched(false);
    onClose();
  };
  const save = async () => {
    setSaving(true);
    setCurrentError(undefined);
    try {
      await changePassword.mutateAsync(
        buildChangePasswordRequest(hasPassword, currentPassword, newPassword, confirmNewPassword),
      );
      toast.show(t('profile.password.saved'));
      close();
    } catch (error) {
      if (isApiError(error) && error.code === 2014) setCurrentError(getErrorMessage(error));
      else
        toast.error(
          isApiError(error) && error.code === 2015 ? t('profile.password.sameAsCurrent') : getErrorMessage(error),
        );
    } finally {
      setSaving(false);
    }
  };
  return (
    <Sheet
      visible={visible}
      onClose={close}
      title={t(hasPassword ? 'profile.password.change' : 'profile.password.set')}
    >
      {hasPassword ? (
        <Input
          label={t('profile.password.current')}
          value={currentPassword}
          onChangeText={setCurrentPassword}
          password
          error={currentError}
        />
      ) : null}
      <Input
        label={t('profile.password.new')}
        value={newPassword}
        onChangeText={setNewPassword}
        onBlur={() => setNewTouched(true)}
        password
        hint={t('auth.passwordRules.hint')}
        error={newTouched && newPassword ? (passwordIssue(newPassword) ?? undefined) : undefined}
      />
      <Input
        label={t('profile.password.confirm')}
        value={confirmNewPassword}
        onChangeText={setConfirmNewPassword}
        password
        error={mismatch ? t('profile.password.mismatch') : undefined}
      />
      <Button
        title={t('common.save')}
        onPress={() => void save()}
        loading={saving || changePassword.isPending}
        disabled={
          (hasPassword && !currentPassword) ||
          !isStrongPassword(newPassword) ||
          mismatch ||
          confirmNewPassword !== newPassword
        }
      />
    </Sheet>
  );
}
