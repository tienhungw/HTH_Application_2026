import { useState } from 'react';
import { Image, StyleSheet, View } from 'react-native';
import { launchImageLibraryAsync } from 'expo-image-picker';
import { useTranslation } from 'react-i18next';
import { Button, Input, Sheet, Text } from '@/components/ui';
import { spacing } from '@/constants/theme';
import { can, clubNameMatches, confirmClubDelete } from '../logic';
import type { ClubRole, ClubSchedule } from '../types';
import { useTheme } from '@/hooks/useTheme';

export function ClubSettingsSheet({
  visible,
  role,
  onClose,
  onEdit,
  onPosts,
  onSchedules,
  onMembers,
  onDelete,
}: {
  visible: boolean;
  role?: ClubRole | null;
  onClose: () => void;
  onEdit: () => void;
  onPosts: () => void;
  onSchedules: () => void;
  onMembers: () => void;
  onDelete: () => void;
}) {
  const { t } = useTranslation();
  return (
    <Sheet visible={visible} onClose={onClose} title={t('club.settings.title')} testID="club-settings-sheet">
      {can(role, 'UPDATE_CLUB') ? (
        <Button title={t('club.settings.editInfo')} variant="secondary" onPress={onEdit} testID="settings-edit-info" />
      ) : null}
      {can(role, 'MANAGE_POSTS') ? (
        <Button title={t('club.settings.posts')} variant="secondary" onPress={onPosts} testID="settings-posts" />
      ) : null}
      {can(role, 'MANAGE_SCHEDULES') ? (
        <Button
          title={t('club.settings.schedules')}
          variant="secondary"
          onPress={onSchedules}
          testID="settings-schedules"
        />
      ) : null}
      {can(role, 'MANAGE_MEMBERS') ? (
        <Button title={t('club.settings.members')} variant="secondary" onPress={onMembers} testID="settings-members" />
      ) : null}
      {can(role, 'DELETE_CLUB') ? (
        <Button
          title={t('club.settings.delete')}
          variant="danger-outline"
          onPress={onDelete}
          testID="settings-delete"
        />
      ) : null}
    </Sheet>
  );
}

export function DeleteClubDialog({
  visible,
  clubName,
  loading,
  onClose,
  onDelete,
}: {
  visible: boolean;
  clubName: string;
  loading?: boolean;
  onClose: () => void;
  onDelete: (confirmName: string) => void;
}) {
  const styles = useStyles();
  const { t } = useTranslation();
  const [confirmName, setConfirmName] = useState('');
  const matches = clubNameMatches(confirmName, clubName);
  return (
    <Sheet visible={visible} onClose={onClose} title={t('club.settings.deleteTitle')} testID="delete-club-dialog">
      <Text variant="bodySm">{t('club.settings.deleteConfirm', { name: clubName })}</Text>
      <Input
        label={t('club.settings.typeName')}
        value={confirmName}
        onChangeText={setConfirmName}
        testID="delete-club-confirm-name"
      />
      <View style={styles.actions}>
        <Button title={t('common.cancel')} variant="secondary" onPress={onClose} />
        <Button
          title={t('club.settings.delete')}
          variant="danger-outline"
          disabled={!matches}
          loading={loading}
          onPress={() => confirmClubDelete(confirmName, clubName, onDelete)}
          testID="delete-club-confirm"
        />
      </View>
    </Sheet>
  );
}

export function PostEditorSheet({
  visible,
  post,
  loading,
  onClose,
  onSave,
}: {
  visible: boolean;
  post?: { id?: number; title: string; content: string; pinned?: boolean; imageUrl?: string | null } | null;
  loading?: boolean;
  onClose: () => void;
  onSave: (data: {
    id?: number;
    title: string;
    content: string;
    pinned: boolean;
    image?: { uri: string };
    clearImage: boolean;
  }) => void;
}) {
  const styles = useStyles();
  const { t } = useTranslation();
  const [title, setTitle] = useState(post?.title ?? '');
  const [content, setContent] = useState(post?.content ?? '');
  const [pinned, setPinned] = useState(post?.pinned ?? false);
  const [image, setImage] = useState<{ uri: string } | null>(null);
  const [clearImage, setClearImage] = useState(false);
  const hasUnchangedImage = !!post?.imageUrl && !image && !clearImage;
  const chooseImage = async () => {
    const result = await launchImageLibraryAsync({
      mediaTypes: ['images'],
      allowsEditing: true,
      aspect: [16, 9],
      quality: 0.82,
    });
    if (!result.canceled && result.assets[0]) {
      setImage({ uri: result.assets[0].uri });
      setClearImage(false);
    }
  };
  return (
    <Sheet
      visible={visible}
      onClose={onClose}
      title={t(post?.id ? 'club.posts.edit' : 'club.posts.create')}
      testID="post-editor-sheet"
    >
      <Input label={t('club.posts.title')} value={title} onChangeText={setTitle} maxLength={150} testID="post-title" />
      <Input
        label={t('club.posts.content')}
        value={content}
        onChangeText={setContent}
        multiline
        maxLength={3000}
        testID="post-content"
      />
      {image || post?.imageUrl ? (
        <Image source={{ uri: image?.uri ?? post?.imageUrl ?? undefined }} style={styles.postImage} />
      ) : null}
      <Button title={t('club.posts.chooseImage')} variant="secondary" onPress={() => void chooseImage()} />
      {post?.imageUrl ? (
        <Button
          title={t(clearImage ? 'club.posts.imageRemoved' : 'club.posts.removeImage')}
          variant="secondary"
          onPress={() => {
            setImage(null);
            setClearImage(true);
          }}
        />
      ) : null}
      {hasUnchangedImage ? <Text variant="caption">{t('club.posts.replaceImageRequired')}</Text> : null}
      <Button
        title={t(pinned ? 'club.posts.unpin' : 'club.posts.pin')}
        variant="secondary"
        onPress={() => setPinned((v) => !v)}
        testID="post-pin-toggle"
      />
      <Button
        title={t('common.save')}
        loading={loading}
        disabled={title.trim().length < 3 || content.trim().length < 1 || hasUnchangedImage}
        onPress={() =>
          onSave({
            id: post?.id,
            title: title.trim(),
            content: content.trim(),
            pinned,
            image: image ?? undefined,
            clearImage,
          })
        }
        testID="post-save"
      />
    </Sheet>
  );
}

export function ScheduleEditorSheet({
  visible,
  schedule,
  loading,
  onClose,
  onSave,
}: {
  visible: boolean;
  schedule?: Partial<ClubSchedule> | null;
  loading?: boolean;
  onClose: () => void;
  onSave: (data: Partial<ClubSchedule>) => void;
}) {
  const { t } = useTranslation();
  const [title, setTitle] = useState(schedule?.title ?? '');
  const [day, setDay] = useState(String(schedule?.dayOfWeek ?? 1));
  const [time, setTime] = useState(schedule?.startTime ?? '07:00');
  const [duration, setDuration] = useState(String(schedule?.durationMinutes ?? 60));
  const [location, setLocation] = useState(schedule?.locationName ?? '');
  const [note, setNote] = useState(schedule?.note ?? '');
  return (
    <Sheet
      visible={visible}
      onClose={onClose}
      title={t(schedule?.id ? 'club.schedules.edit' : 'club.schedules.create')}
      testID="schedule-editor-sheet"
    >
      <Input
        label={t('club.schedules.title')}
        value={title}
        onChangeText={setTitle}
        maxLength={100}
        testID="schedule-title"
      />
      <Input
        label={t('club.schedules.weekday')}
        value={day}
        onChangeText={setDay}
        keyboardType="number-pad"
        maxLength={1}
        testID="schedule-weekday"
      />
      <Input
        label={t('club.schedules.time')}
        value={time}
        onChangeText={setTime}
        placeholder="HH:mm"
        maxLength={5}
        testID="schedule-time"
      />
      <Input
        label={t('club.schedules.duration')}
        value={duration}
        onChangeText={setDuration}
        keyboardType="number-pad"
        maxLength={3}
        unit={t('club.schedules.minutes')}
        testID="schedule-duration"
      />
      <Input
        label={t('club.schedules.location')}
        value={location}
        onChangeText={setLocation}
        maxLength={200}
        testID="schedule-location"
      />
      <Input
        label={t('club.schedules.note')}
        value={note}
        onChangeText={setNote}
        maxLength={500}
        testID="schedule-note"
      />
      <Button
        title={t('common.save')}
        loading={loading}
        disabled={
          title.trim().length < 3 ||
          !location.trim() ||
          location.trim().length < 3 ||
          !/^\d{2}:\d{2}$/.test(time) ||
          Number(day) < 1 ||
          Number(day) > 7 ||
          Number(duration) < 15 ||
          Number(duration) > 300
        }
        onPress={() =>
          onSave({
            id: schedule?.id,
            title: title.trim(),
            dayOfWeek: Number(day),
            startTime: time,
            durationMinutes: Number(duration),
            locationName: location.trim(),
            note: note.trim(),
            active: true,
          })
        }
        testID="schedule-save"
      />
    </Sheet>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    actions: { flexDirection: 'row', gap: spacing.sm },
    card: { backgroundColor: colors.surface },
    postImage: { width: '100%', height: 160, borderRadius: 12 },
  });
}
