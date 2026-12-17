import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { launchImageLibraryAsync } from 'expo-image-picker';
import { Button, Dialog, Sheet, toast } from '@/components/ui';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { useDeleteAvatar, useUploadAvatar } from '../hooks';

export function AvatarActionsSheet({
  visible,
  hasAvatar,
  onClose,
}: {
  visible: boolean;
  hasAvatar: boolean;
  onClose: () => void;
}) {
  const { t } = useTranslation();
  const upload = useUploadAvatar();
  const remove = useDeleteAvatar();
  const [confirmDelete, setConfirmDelete] = useState(false);
  const pick = async () => {
    const result = await launchImageLibraryAsync({
      mediaTypes: ['images'],
      allowsEditing: true,
      aspect: [1, 1],
      quality: 0.8,
    });
    const asset = result.canceled ? null : result.assets[0];
    if (!asset) return;
    try {
      await upload.mutateAsync({ uri: asset.uri, mimeType: asset.mimeType, fileName: asset.fileName });
      onClose();
    } catch (error) {
      toast.error(isApiError(error) && error.code === 3013 ? t('profile.avatar.invalid') : getErrorMessage(error));
    }
  };
  const deleteAvatar = async () => {
    try {
      await remove.mutateAsync();
      setConfirmDelete(false);
      onClose();
    } catch (error) {
      toast.error(getErrorMessage(error));
    }
  };
  return (
    <>
      <Sheet visible={visible} onClose={onClose} title={t('profile.avatar.title')}>
        <Button
          title={t('profile.avatar.choose')}
          variant="secondary"
          onPress={() => void pick()}
          loading={upload.isPending}
        />
        {hasAvatar ? (
          <Button title={t('profile.avatar.delete')} variant="danger-outline" onPress={() => setConfirmDelete(true)} />
        ) : null}
      </Sheet>
      <Dialog
        visible={confirmDelete}
        title={t('profile.avatar.deleteTitle')}
        message={t('profile.avatar.deleteMessage')}
        confirmLabel={t('profile.avatar.delete')}
        confirmVariant="danger-outline"
        cancelLabel={t('common.cancel')}
        onCancel={() => setConfirmDelete(false)}
        onConfirm={() => void deleteAvatar()}
      />
    </>
  );
}
