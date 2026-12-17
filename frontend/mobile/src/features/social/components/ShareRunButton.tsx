import { useState } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Button, toast } from '@/components/ui';
import { useMyProfile } from '@/features/profile';
import { getErrorMessage } from '@/lib/errors';
import { useSession } from '@/stores/session';
import { uuidv4 } from '@/utils/id';
import { openConversationWith, sendPending } from '../hooks';
import { useChatStore, type PendingMessage } from '../store';
import { FriendPickerSheet } from './Sheets';

/**
 * E8 "Chia sẻ": chọn bạn (FriendPickerSheet) → mở / tạo hội thoại → vào F3 → gửi thẻ buổi chạy {type ROUTE, runId}.
 * Tin hiện ngay ở F3 dạng "Đang gửi"; lỗi (4022 ROUTE_SHARING_UNAVAILABLE, 4023 RUN_NOT_FOUND…) → hiện lời
 * server và tin chuyển "Gửi lỗi".
 */
export function ShareRunButton({ runId }: { runId: string }) {
  const { t } = useTranslation();
  const client = useQueryClient();
  const accountId = useSession((s) => s.account?.id ?? null);
  const myId = useMyProfile().data?.userId ?? accountId;
  const [open, setOpen] = useState(false);
  const [busy, setBusy] = useState(false);

  const share = async (friendUserId: string) => {
    setBusy(true);
    try {
      const conversation = await openConversationWith(friendUserId);
      setOpen(false);
      if (!conversation.id) {
        return;
      }
      const p: PendingMessage = {
        clientMessageId: uuidv4(),
        conversationId: conversation.id,
        type: 'ROUTE',
        status: 'sending',
        createdAt: new Date().toISOString(),
        runId,
      };
      useChatStore.getState().addPending(p);
      await sendPending(client, p, myId);
    } catch (e) {
      toast.error(getErrorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <Button title={t('social.share.button')} variant="secondary" onPress={() => setOpen(true)} testID="run-share" />
      <FriendPickerSheet
        visible={open}
        busy={busy}
        onClose={() => setOpen(false)}
        onPick={(f) => {
          if (f.user?.userId) {
            void share(f.user.userId);
          }
        }}
      />
    </>
  );
}
