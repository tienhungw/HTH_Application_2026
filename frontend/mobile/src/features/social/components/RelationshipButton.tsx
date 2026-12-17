import { useState } from 'react';
import { router } from 'expo-router';
import { useQueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Button, Dialog, toast, type ButtonVariant } from '@/components/ui';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { invalidateRelations, runRelationAction, type RelationAction } from '../hooks';
import { socialApi } from '../api';
import { SocialError, type RelationshipStatus } from '../types';

/**
 * Nút theo quan hệ (C2, F4; D3 không có "bạn chung"):
 * NONE "Kết bạn" → POST /friends/requests; REQUEST_SENT "Đã gửi" → hỏi "Thu hồi lời mời?" → DELETE;
 * REQUEST_RECEIVED "Chấp nhận" → PATCH ACCEPT; FRIEND "Bạn bè" → F4; SELF → ẩn.
 * Cập nhật lạc quan, lỗi thì quay lại trạng thái cũ. 4003 / 4004 → hỏi lại quan hệ thật; 4007 / 4008 → message server;
 * 4009 → "Người dùng không còn khả dụng".
 */
type Plan = { label: string; variant: ButtonVariant; action: RelationAction | 'open' | null; next: RelationshipStatus };

export function relationshipPlan(status: RelationshipStatus, t: (k: string) => string): Plan | null {
  switch (status) {
    case 'NONE':
      return { label: t('social.relation.add'), variant: 'primary', action: 'request', next: 'REQUEST_SENT' };
    case 'REQUEST_SENT':
      return { label: t('social.relation.sent'), variant: 'secondary', action: 'cancel', next: 'NONE' };
    case 'REQUEST_RECEIVED':
      return { label: t('social.relation.accept'), variant: 'primary', action: 'accept', next: 'FRIEND' };
    case 'FRIEND':
      return { label: t('social.relation.friend'), variant: 'secondary', action: 'open', next: 'FRIEND' };
    default:
      return null;
  }
}

export type RelationshipButtonProps = {
  userId: string;
  relationship: RelationshipStatus;
  /** Gọi sau khi quan hệ đổi (để màn cha cập nhật). */
  onChanged?: (status: RelationshipStatus) => void;
  size?: 'md' | 'lg';
  testID?: string;
};

export function RelationshipButton({
  userId,
  relationship,
  onChanged,
  size = 'md',
  testID = 'relation',
}: RelationshipButtonProps) {
  const { t } = useTranslation();
  const client = useQueryClient();
  const [status, setStatus] = useState<RelationshipStatus>(relationship);
  const [synced, setSynced] = useState(relationship);
  const [busy, setBusy] = useState(false);
  const [confirmCancel, setConfirmCancel] = useState(false);

  // Server trả trạng thái mới (làm mới danh sách) → theo server
  if (relationship !== synced) {
    setSynced(relationship);
    setStatus(relationship);
  }

  const plan = relationshipPlan(status, t);
  if (!plan) {
    return null;
  }

  const run = async (action: RelationAction, next: RelationshipStatus) => {
    const previous = status;
    setStatus(next);
    setBusy(true);
    try {
      await runRelationAction(action, userId);
      onChanged?.(next);
    } catch (e) {
      setStatus(previous);
      if (
        isApiError(e) &&
        (e.code === SocialError.ALREADY_FRIENDS || e.code === SocialError.FRIEND_REQUEST_ALREADY_SENT)
      ) {
        const fresh = await socialApi.relationship(userId).catch(() => null);
        if (fresh?.relationship) {
          setStatus(fresh.relationship);
          onChanged?.(fresh.relationship);
        }
      } else if (isApiError(e) && e.code === SocialError.USER_NOT_AVAILABLE) {
        toast.error(t('social.relation.unavailable'));
      } else {
        toast.error(getErrorMessage(e));
      }
    } finally {
      setBusy(false);
      invalidateRelations(client);
    }
  };

  const onPress = () => {
    if (plan.action === 'open') {
      router.push({ pathname: '/social/friend/[userId]', params: { userId } });
    } else if (plan.action === 'cancel') {
      setConfirmCancel(true);
    } else if (plan.action) {
      void run(plan.action, plan.next);
    }
  };

  return (
    <>
      <Button
        title={plan.label}
        variant={plan.variant}
        size={size}
        loading={busy}
        onPress={onPress}
        testID={`${testID}-${status}`}
      />
      <Dialog
        visible={confirmCancel}
        title={t('social.relation.cancelTitle')}
        confirmLabel={t('social.relation.cancelConfirm')}
        cancelLabel={t('common.cancel')}
        onConfirm={() => {
          setConfirmCancel(false);
          void run('cancel', 'NONE');
        }}
        onCancel={() => setConfirmCancel(false)}
        testID={`${testID}-cancel-dialog`}
      />
    </>
  );
}
