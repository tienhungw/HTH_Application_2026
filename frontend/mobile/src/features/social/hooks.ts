import { router } from 'expo-router';
import {
  keepPreviousData,
  useInfiniteQuery,
  useMutation,
  useQuery,
  useQueryClient,
  type InfiniteData,
  type QueryClient,
} from '@tanstack/react-query';
import { notificationKeys } from '@/features/notifications';
import { uploadChatMedia } from '@/lib/upload';
import { socialApi } from './api';
import { upsertMessage, useChatStore, type PendingMessage } from './store';
import type {
  ChatMessage,
  Conversation,
  ConversationPage,
  CreateReportRequest,
  MessagePage,
  SendMessageRequest,
  UserSearchItem,
} from './types';

export const PAGE_SIZE = 20;
export const MESSAGE_PAGE_SIZE = 30;

export const socialKeys = {
  all: ['social'] as const,
  friends: (keyword: string) => ['social', 'friends', keyword] as const,
  friendsAll: ['social', 'friends'] as const,
  requests: (direction: string) => ['social', 'requests', direction] as const,
  requestsAll: ['social', 'requests'] as const,
  search: (keyword: string) => ['social', 'search', keyword] as const,
  searchAll: ['social', 'search'] as const,
  suggestions: (size: number) => ['social', 'suggestions', size] as const,
  suggestionsAll: ['social', 'suggestions'] as const,
  relationship: (userId: string) => ['social', 'relationship', userId] as const,
  profile: (userId: string) => ['social', 'profile', userId] as const,
  clubStats: (userId: string) => ['social', 'club-stats', userId] as const,
  conversations: ['social', 'conversations'] as const,
  conversation: (id: string) => ['social', 'conversation', id] as const,
  messages: (id: string) => ['social', 'messages', id] as const,
  invitations: (direction: string) => ['social', 'invitations', direction] as const,
  invitationsAll: ['social', 'invitations'] as const,
};

const nextPage = <T extends { hasNext?: boolean }>(last: T, _all: T[], lastParam: number) =>
  last.hasNext ? lastParam + 1 : undefined;

// ---------- Bạn bè, tìm kiếm ----------

export function useFriends(keyword = '') {
  return useInfiniteQuery({
    queryKey: socialKeys.friends(keyword),
    queryFn: ({ pageParam }) => socialApi.friends(pageParam, PAGE_SIZE, keyword || undefined),
    initialPageParam: 0,
    getNextPageParam: nextPage,
  });
}

/**
 * Tab Bạn bè có thanh chuyển trang: mỗi lần chỉ lấy đúng 1 trang 20 người (GET /friends?keyword&page&size).
 * Khóa nằm trong nhóm friendsAll nên invalidateRelations (hủy kết bạn, chấp nhận lời mời…) làm mới trang đang xem.
 */
export function useFriendsPage(keyword: string, page: number) {
  return useQuery({
    queryKey: [...socialKeys.friends(keyword), 'page', page] as const,
    queryFn: () => socialApi.friends(page, PAGE_SIZE, keyword || undefined),
    placeholderData: keepPreviousData,
  });
}

/** Lời mời kết bạn theo trang (Đã nhận / Đã gửi); khóa trong nhóm requestsAll. */
export function useFriendRequestsPage(direction: 'RECEIVED' | 'SENT', page: number, enabled = true) {
  return useQuery({
    queryKey: [...socialKeys.requests(direction), 'page', page] as const,
    queryFn: () => socialApi.requests(direction, page, PAGE_SIZE),
    placeholderData: keepPreviousData,
    enabled,
  });
}

export function useFriendRequests(direction: 'RECEIVED' | 'SENT') {
  return useInfiniteQuery({
    queryKey: socialKeys.requests(direction),
    queryFn: ({ pageParam }) => socialApi.requests(direction, pageParam, PAGE_SIZE),
    initialPageParam: 0,
    getNextPageParam: nextPage,
  });
}

/** Gợi ý kết bạn (trang chủ: một trang nhỏ; Danh sách vận động viên: cuộn vô hạn). */
export function useUserSuggestions(size = PAGE_SIZE, enabled = true) {
  return useInfiniteQuery({
    queryKey: socialKeys.suggestions(size),
    queryFn: ({ pageParam }) => socialApi.suggestions(pageParam, size),
    initialPageParam: 0,
    getNextPageParam: nextPage,
    enabled,
  });
}

/** C2: dưới 2 ký tự không gọi; React Query hủy request cũ (signal) khi từ khóa đổi. */
export const SEARCH_MIN_LENGTH = 2;
export function useUserSearch(keyword: string, excludeFriends = false) {
  const k = keyword.trim();
  return useInfiniteQuery({
    queryKey: [...socialKeys.search(k), excludeFriends ? 'non-friends' : 'all'] as const,
    queryFn: ({ pageParam, signal }) => socialApi.search(k, pageParam, PAGE_SIZE, signal, excludeFriends),
    initialPageParam: 0,
    getNextPageParam: nextPage,
    enabled: k.length >= SEARCH_MIN_LENGTH,
  });
}

export type AthleteFilter = 'all' | 'others' | 'friends';
export type AthletePage = { items: UserSearchItem[]; totalPages: number; totalElements: number };

type RawPage<T> = { items?: T[]; totalPages?: number; totalElements?: number };
const toAthletePage = <T>(res: RawPage<T>, map: (item: T) => UserSearchItem): AthletePage => ({
  items: (res.items ?? []).map(map),
  totalPages: res.totalPages ?? 0,
  totalElements: res.totalElements ?? 0,
});
const asFriend = (f: { user?: UserSearchItem['user'] }): UserSearchItem => ({ user: f.user, relationship: 'FRIEND' });
const same = (item: UserSearchItem) => item;

/**
 * Màn Vận động viên theo từng trang (thanh chuyển trang): mỗi trang 20 người, chỉ tải phần server cần cho trang đó.
 * - Bạn bè: GET /friends?keyword
 * - Có từ khóa: GET /social/users/search (Chưa là bạn bè: excludeFriends=true)
 * - Chưa là bạn bè, ô trống: GET /social/users/suggestions
 * - Tất cả, ô trống: dãy liên tục "bạn bè rồi gợi ý" (gợi ý đã loại mọi người có quan hệ nên không trùng), cắt 20 / trang.
 *   Tổng lấy từ trang 0 của mỗi nguồn; một trang ghép cần nhiều nhất 1 trang bạn bè + 2 trang gợi ý (đều có cache).
 * Khóa nằm ngoài các nhóm invalidateRelations: bấm Kết bạn chỉ đổi nút trên dòng, trang không tải lại / xô lệch.
 */
export function useAthletePage(filter: AthleteFilter, keyword: string, page: number) {
  const client = useQueryClient();
  const k = keyword.trim();
  const searching = k.length >= SEARCH_MIN_LENGTH;
  const combined = filter === 'all' && !searching;
  const friendKeyword = filter === 'friends' && searching ? k : '';
  const friends = (n: number) => ({
    queryKey: ['social', 'athletes', 'friends', friendKeyword, n] as const,
    queryFn: async () => toAthletePage(await socialApi.friends(n, PAGE_SIZE, friendKeyword || undefined), asFriend),
  });
  const suggestions = (n: number) => ({
    queryKey: ['social', 'athletes', 'suggestions', n] as const,
    queryFn: async () => toAthletePage(await socialApi.suggestions(n, PAGE_SIZE), same),
  });
  const search = (n: number) => ({
    queryKey: ['social', 'athletes', 'search', k, filter === 'others', n] as const,
    queryFn: async ({ signal }: { signal: AbortSignal }) =>
      toAthletePage(await socialApi.search(k, n, PAGE_SIZE, signal, filter === 'others'), same),
  });
  const friendHead = useQuery({ ...friends(0), enabled: combined });
  const suggestionHead = useQuery({ ...suggestions(0), enabled: combined });
  const friendCount = friendHead.data?.totalElements ?? 0;
  const suggestionCount = suggestionHead.data?.totalElements ?? 0;
  const ready = !combined || (friendHead.isSuccess && suggestionHead.isSuccess);
  // Trang ghép [page*20, page*20+20) của dãy "bạn bè rồi gợi ý"
  const combinedPage = {
    queryKey: ['social', 'athletes', 'all', friendCount, suggestionCount, page] as const,
    queryFn: async (): Promise<AthletePage> => {
      const from = page * PAGE_SIZE;
      const to = from + PAGE_SIZE;
      const rows: UserSearchItem[] = [];
      if (from < friendCount) rows.push(...(await client.ensureQueryData(friends(page))).items);
      const sFrom = Math.max(0, from - friendCount);
      const sTo = Math.min(suggestionCount, to - friendCount);
      for (let n = Math.floor(sFrom / PAGE_SIZE); sTo > sFrom && n <= Math.floor((sTo - 1) / PAGE_SIZE); n++) {
        const chunk = (await client.ensureQueryData(suggestions(n))).items;
        const offset = n * PAGE_SIZE;
        rows.push(...chunk.slice(Math.max(0, sFrom - offset), sTo - offset));
      }
      const total = friendCount + suggestionCount;
      return { items: rows.slice(0, PAGE_SIZE), totalElements: total, totalPages: Math.ceil(total / PAGE_SIZE) };
    },
  };
  const source = combined
    ? combinedPage
    : filter === 'friends'
      ? friends(page)
      : searching
        ? search(page)
        : suggestions(page);
  const query = useQuery<AthletePage>({ ...source, enabled: ready, placeholderData: keepPreviousData });
  const failed = combined ? (friendHead.error ?? suggestionHead.error ?? query.error) : query.error;
  return {
    items: query.data?.items ?? [],
    page,
    totalPages: query.data?.totalPages ?? 0,
    totalElements: query.data?.totalElements ?? 0,
    isPending: !failed && (query.isPending || !ready),
    isFetching: query.isFetching,
    isPlaceholderData: query.isPlaceholderData,
    error: failed,
  };
}

export function useRelationship(userId: string | undefined) {
  return useQuery({
    queryKey: socialKeys.relationship(userId ?? 'none'),
    queryFn: () => socialApi.relationship(userId as string),
    enabled: !!userId,
  });
}

export function usePublicProfile(userId: string | undefined) {
  return useQuery({
    queryKey: socialKeys.profile(userId ?? 'none'),
    queryFn: () => socialApi.publicProfile(userId as string),
    enabled: !!userId,
  });
}

export function useClubStats(userId: string | undefined) {
  return useQuery({
    queryKey: socialKeys.clubStats(userId ?? 'none'),
    queryFn: () => socialApi.clubStats(userId as string),
    enabled: !!userId,
  });
}

/** Sau khi đổi quan hệ: làm mới danh sách bạn, lời mời, kết quả tìm, quan hệ, hội thoại (canSend). */
export function invalidateRelations(client: QueryClient) {
  void client.invalidateQueries({ queryKey: socialKeys.friendsAll });
  void client.invalidateQueries({ queryKey: socialKeys.requestsAll });
  void client.invalidateQueries({ queryKey: socialKeys.searchAll });
  void client.invalidateQueries({ queryKey: socialKeys.suggestionsAll });
  void client.invalidateQueries({ queryKey: ['social', 'relationship'] });
  void client.invalidateQueries({ queryKey: socialKeys.conversations });
}

export type RelationAction = 'request' | 'cancel' | 'accept' | 'decline' | 'unfriend';

export function runRelationAction(action: RelationAction, userId: string): Promise<unknown> {
  switch (action) {
    case 'request':
      return socialApi.sendRequest(userId);
    case 'cancel':
      return socialApi.cancelRequest(userId);
    case 'accept':
      return socialApi.respondRequest(userId, 'ACCEPT');
    case 'decline':
      return socialApi.respondRequest(userId, 'DECLINE');
    default:
      return socialApi.unfriend(userId);
  }
}

export function useRelationAction() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: ({ action, userId }: { action: RelationAction; userId: string }) => runRelationAction(action, userId),
    onSettled: () => invalidateRelations(client),
  });
}

export function useReport() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (body: CreateReportRequest) => socialApi.report(body),
    onSuccess: () => client.invalidateQueries({ queryKey: ['social', 'reports', 'mine'] }),
  });
}

export function useMyReports() {
  return useQuery({ queryKey: ['social', 'reports', 'mine'], queryFn: () => socialApi.myReports() });
}

// ---------- Chat ----------

export function useConversations() {
  return useInfiniteQuery({
    queryKey: socialKeys.conversations,
    queryFn: ({ pageParam }) => socialApi.conversations(pageParam, PAGE_SIZE),
    initialPageParam: 0,
    getNextPageParam: nextPage,
  });
}

export function useConversation(id: string | undefined) {
  return useQuery({
    queryKey: socialKeys.conversation(id ?? 'none'),
    queryFn: () => socialApi.conversation(id as string),
    enabled: !!id,
  });
}

/** Tin nhắn mới nhất trước; cuộn lên (cuối FlatList inverted) tải tin cũ bằng beforeSeq = nextCursor. */
export function useMessages(id: string | undefined) {
  return useInfiniteQuery({
    queryKey: socialKeys.messages(id ?? 'none'),
    queryFn: ({ pageParam }) => socialApi.messages(id as string, pageParam, MESSAGE_PAGE_SIZE),
    initialPageParam: undefined as number | undefined,
    getNextPageParam: (last) => (last.hasMore && last.nextCursor ? last.nextCursor : undefined),
    enabled: !!id,
  });
}

/** Mở (hoặc tạo) hội thoại với một người bạn rồi vào F3. Dùng ở F1, F4, E8 (chia sẻ). */
/** Lấy (hoặc tạo) hội thoại 1-1, không điều hướng. */
export function fetchConversationWith(friendUserId: string): Promise<Conversation> {
  return socialApi.openConversation(friendUserId);
}

export async function openConversationWith(friendUserId: string): Promise<Conversation> {
  const conversation = await socialApi.openConversation(friendUserId);
  if (conversation.id) {
    router.push({ pathname: '/social/chat/[conversationId]', params: { conversationId: conversation.id } });
  }
  return conversation;
}

type MessagesData = InfiniteData<MessagePage, number | undefined>;
type ConversationsData = InfiniteData<ConversationPage, number>;

/** Ghi tin (mới / thu hồi) vào cache tin của hội thoại, bỏ pending cùng clientMessageId. */
export function putMessage(client: QueryClient, message: ChatMessage) {
  const id = message.conversationId;
  if (!id) {
    return;
  }
  client.setQueryData<MessagesData>(socialKeys.messages(id), (data) => {
    if (!data || data.pages.length === 0) {
      return data;
    }
    const exists = data.pages.some((p) => (p.items ?? []).some((m) => m.id === message.id));
    const pages = data.pages.map((p, i) => {
      const items = p.items ?? [];
      if (exists) {
        return { ...p, items: items.map((m) => (m.id === message.id ? { ...m, ...message } : m)) };
      }
      return i === 0 ? { ...p, items: upsertMessage(items, message) } : p;
    });
    return { ...data, pages };
  });
  if (message.clientMessageId) {
    useChatStore.getState().removePending(id, message.clientMessageId);
  }
}

/**
 * Tin mới (socket hoặc response): cập nhật tin cuối, đưa hội thoại lên đầu, tăng unread (trừ khi đang mở đúng hội
 * thoại đó hoặc tin của mình), cập nhật badge chat ở Trang chủ.
 */
export function applyIncomingMessage(client: QueryClient, message: ChatMessage, myId: string | null, recalled = false) {
  putMessage(client, message);
  const id = message.conversationId;
  const active = useChatStore.getState().activeConversationId === id;
  const fromOther = !!myId && message.senderId !== myId;
  let found = false;
  client.setQueryData<ConversationsData>(socialKeys.conversations, (data) => {
    if (!data) {
      return data;
    }
    const all = data.pages.flatMap((p) => p.items ?? []);
    const current = all.find((c) => c.id === id);
    if (!current) {
      return data;
    }
    found = true;
    const isLast = !current.lastMessage || (current.lastMessage.seq ?? 0) <= (message.seq ?? 0);
    const updated: Conversation = {
      ...current,
      lastMessage: isLast ? message : current.lastMessage,
      lastMessageAt: recalled ? current.lastMessageAt : (message.createdAt ?? current.lastMessageAt),
      unreadCount: !recalled && fromOther && !active ? (current.unreadCount ?? 0) + 1 : current.unreadCount,
    };
    // Thu hồi: giữ nguyên vị trí; tin mới: đưa hội thoại lên đầu trang 1
    const pages = recalled
      ? data.pages.map((p) => ({ ...p, items: (p.items ?? []).map((c) => (c.id === id ? updated : c)) }))
      : data.pages.map((p, i) => {
          const rest = (p.items ?? []).filter((c) => c.id !== id);
          return { ...p, items: i === 0 ? [updated, ...rest] : rest };
        });
    return { ...data, pages };
  });
  if (!found && !recalled) {
    void client.invalidateQueries({ queryKey: socialKeys.conversations });
  }
  if (!recalled && fromOther && !active) {
    void client.invalidateQueries({ queryKey: notificationKeys.chatUnread });
  }
}

/** Gửi một tin (pending): upload media nếu cần → POST → thay pending bằng tin thật; lỗi → "Gửi lỗi". */
export async function sendPending(client: QueryClient, p: PendingMessage, myId: string | null): Promise<void> {
  const store = useChatStore.getState();
  try {
    let { mediaPublicId, mediaUrl } = p;
    if ((p.type === 'IMAGE' || p.type === 'VOICE') && !mediaPublicId && p.localUri) {
      store.updatePending(p.conversationId, p.clientMessageId, { status: 'uploading', error: undefined });
      const uploaded = await uploadChatMedia(p.conversationId, p.type, p.localUri);
      mediaPublicId = uploaded.publicId;
      mediaUrl = uploaded.secureUrl;
      store.updatePending(p.conversationId, p.clientMessageId, { mediaPublicId, mediaUrl });
    }
    store.updatePending(p.conversationId, p.clientMessageId, { status: 'sending', error: undefined });
    const body: SendMessageRequest = {
      clientMessageId: p.clientMessageId,
      type: p.type,
      ...(p.content !== undefined ? { content: p.content } : {}),
      ...(mediaPublicId ? { mediaPublicId, mediaUrl } : {}),
      ...(p.mediaDurationSeconds !== undefined ? { mediaDurationSeconds: p.mediaDurationSeconds } : {}),
      ...(p.runId ? { runId: p.runId } : {}),
    };
    const message = await socialApi.send(p.conversationId, body);
    applyIncomingMessage(client, { ...message, conversationId: message.conversationId ?? p.conversationId }, myId);
  } catch (e) {
    store.updatePending(p.conversationId, p.clientMessageId, {
      status: 'failed',
      error: e instanceof Error ? e.message : String(e),
    });
    throw e;
  }
}

export function useRecall() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (messageId: string) => socialApi.recall(messageId),
    onSuccess: (message) => applyIncomingMessage(client, message, null, true),
  });
}

/** Đánh dấu đã đọc tới seq; xóa unread của hội thoại trong cache, làm mới badge chat. */
export function useMarkConversationRead() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: ({ id, seq }: { id: string; seq: number }) => socialApi.markRead(id, seq),
    onSuccess: (_r, { id }) => {
      client.setQueryData<ConversationsData>(socialKeys.conversations, (data) =>
        data
          ? {
              ...data,
              pages: data.pages.map((p) => ({
                ...p,
                items: (p.items ?? []).map((c) => (c.id === id ? { ...c, unreadCount: 0 } : c)),
              })),
            }
          : data,
      );
      void client.invalidateQueries({ queryKey: notificationKeys.chatUnread });
    },
  });
}

/** Người kia đã xem tới readSeq: cập nhật otherReadSeq của hội thoại. */
export function applyReadReceipt(client: QueryClient, conversationId: string, readSeq: number) {
  client.setQueryData<Conversation>(socialKeys.conversation(conversationId), (c) =>
    c ? { ...c, otherReadSeq: Math.max(c.otherReadSeq ?? 0, readSeq) } : c,
  );
  client.setQueryData<ConversationsData>(socialKeys.conversations, (data) =>
    data
      ? {
          ...data,
          pages: data.pages.map((p) => ({
            ...p,
            items: (p.items ?? []).map((c) =>
              c.id === conversationId ? { ...c, otherReadSeq: Math.max(c.otherReadSeq ?? 0, readSeq) } : c,
            ),
          })),
        }
      : data,
  );
}

// ---------- Lời mời chạy ----------

export function useInvitations(direction: 'RECEIVED' | 'SENT') {
  return useInfiniteQuery({
    queryKey: socialKeys.invitations(direction),
    queryFn: ({ pageParam }) => socialApi.invitations(direction, pageParam, PAGE_SIZE),
    initialPageParam: 0,
    getNextPageParam: nextPage,
  });
}

export function useCreateInvitation() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: socialApi.createInvitation,
    onSuccess: () => client.invalidateQueries({ queryKey: socialKeys.invitationsAll }),
  });
}

export function useRespondInvitation() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: ({ id, action }: { id: number; action: 'ACCEPT' | 'DECLINE' }) =>
      socialApi.respondInvitation(id, action),
    onSettled: () => client.invalidateQueries({ queryKey: socialKeys.invitationsAll }),
  });
}

export function useCancelInvitation() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => socialApi.cancelInvitation(id),
    onSettled: () => client.invalidateQueries({ queryKey: socialKeys.invitationsAll }),
  });
}
