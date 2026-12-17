import { create } from 'zustand';
import { appEvents } from '@/lib/events';
import type { ChatMessage, MessageType } from './types';

/**
 * Tin đang gửi (pending) theo clientMessageId. Tin hiện ngay "Đang gửi"; khi có response HOẶC tin về qua socket với
 * cùng clientMessageId thì bỏ pending (tin thật đã nằm trong cache) → không nhân đôi. Lỗi → "Gửi lỗi", bấm gửi lại
 * với CÙNG clientMessageId (server không tạo tin trùng).
 */
export type PendingStatus = 'uploading' | 'sending' | 'failed';

export type PendingMessage = {
  clientMessageId: string;
  conversationId: string;
  type: MessageType;
  status: PendingStatus;
  createdAt: string;
  content?: string;
  /** Ảnh / ghi âm trên máy (trước khi upload). */
  localUri?: string;
  mediaDurationSeconds?: number;
  runId?: string;
  /** Đã upload xong: dùng lại khi gửi lại (không upload lại). */
  mediaPublicId?: string;
  mediaUrl?: string;
  error?: string;
};

type ChatState = {
  pending: Record<string, PendingMessage[]>;
  /** Hội thoại đang mở: tin mới của hội thoại này không tăng unread. */
  activeConversationId: string | null;
  addPending: (p: PendingMessage) => void;
  updatePending: (conversationId: string, clientMessageId: string, patch: Partial<PendingMessage>) => void;
  removePending: (conversationId: string, clientMessageId: string) => void;
  setActive: (conversationId: string | null) => void;
  reset: () => void;
};

export const useChatStore = create<ChatState>((set) => ({
  pending: {},
  activeConversationId: null,
  addPending: (p) =>
    set((s) => ({
      pending: {
        ...s.pending,
        [p.conversationId]: [
          p,
          ...(s.pending[p.conversationId] ?? []).filter((x) => x.clientMessageId !== p.clientMessageId),
        ],
      },
    })),
  updatePending: (conversationId, clientMessageId, patch) =>
    set((s) => ({
      pending: {
        ...s.pending,
        [conversationId]: (s.pending[conversationId] ?? []).map((x) =>
          x.clientMessageId === clientMessageId ? { ...x, ...patch } : x,
        ),
      },
    })),
  removePending: (conversationId, clientMessageId) =>
    set((s) => {
      const list = s.pending[conversationId];
      if (!list?.some((x) => x.clientMessageId === clientMessageId)) {
        return s;
      }
      return { pending: { ...s.pending, [conversationId]: list.filter((x) => x.clientMessageId !== clientMessageId) } };
    }),
  setActive: (activeConversationId) => set({ activeConversationId }),
  reset: () => set({ pending: {}, activeConversationId: null }),
}));

appEvents.on((event) => {
  if (event === 'sessionEnded') useChatStore.getState().reset();
});

/** Thêm / thay một tin vào danh sách (mới nhất trước), bỏ trùng theo id hoặc clientMessageId. */
export function upsertMessage(list: readonly ChatMessage[], message: ChatMessage): ChatMessage[] {
  const index = list.findIndex(
    (m) =>
      (message.id !== undefined && m.id === message.id) ||
      (message.clientMessageId !== undefined && m.clientMessageId === message.clientMessageId),
  );
  if (index >= 0) {
    const next = [...list];
    next[index] = { ...list[index], ...message };
    return next;
  }
  return [message, ...list].sort((a, b) => (b.seq ?? 0) - (a.seq ?? 0));
}

/** Tin hiển thị = pending chưa có trên server (mới nhất trước) + tin server. */
export type DisplayMessage = ChatMessage & { pending?: PendingMessage };

export function mergeWithPending(server: readonly ChatMessage[], pending: readonly PendingMessage[]): DisplayMessage[] {
  const known = new Set(server.map((m) => m.clientMessageId).filter(Boolean));
  const waiting: DisplayMessage[] = pending
    .filter((p) => !known.has(p.clientMessageId))
    .map((p) => ({
      clientMessageId: p.clientMessageId,
      conversationId: p.conversationId,
      type: p.type,
      content: p.content,
      mediaUrl: p.mediaUrl ?? p.localUri,
      mediaDurationSeconds: p.mediaDurationSeconds,
      createdAt: p.createdAt,
      recalled: false,
      seq: 0,
      pending: p,
    }));
  return [...waiting, ...server];
}
