import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  ActivityIndicator,
  AppState,
  FlatList,
  KeyboardAvoidingView,
  Pressable,
  Share,
  StyleSheet,
  View,
} from 'react-native';
import { router, useLocalSearchParams } from 'expo-router';
import { launchCameraAsync, launchImageLibraryAsync, requestCameraPermissionsAsync } from 'expo-image-picker';
import { useQueryClient, type QueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { SafeAreaView } from 'react-native-safe-area-context';
import { Avatar, Button, ErrorState, Icon, Sheet, Text, toast } from '@/components/ui';
import { fonts, fontSizes, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { useSocialPublish, useSocialSubscription } from '@/features/notifications';
import { useMyProfile } from '@/features/profile';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { useSession } from '@/stores/session';
import { uuidv4 } from '@/utils/id';
import { TYPING_QUEUE } from '../components/ChatRealtime';
import { Composer, ImageViewer, MessageBubble, TypingIndicator } from '../components/ChatParts';
import { ReportSheet } from '../components/Sheets';
import { VoiceRecorderButton } from '../components/VoiceRecorderButton';
import { sendPending, socialKeys, useConversation, useMarkConversationRead, useMessages, useRecall } from '../hooks';
import { chatRows, seenMessageId, type ChatRow } from '../logic';
import { mergeWithPending, useChatStore, type DisplayMessage, type PendingMessage } from '../store';
import type { Friend, FriendPage, MessageType, TypingEvent, TypingRequest } from '../types';

/**
 * F3 Nhắn tin (F3-Chat.dc.html; D14: không có gọi thoại / video).
 * - Tin: GET .../messages (mới nhất trước, beforeSeq để tải tin cũ), FlatList inverted, dải ngày theo giờ VN.
 * - Gửi: clientMessageId (uuid v4) → hiện ngay "Đang gửi"; response hoặc socket cùng clientMessageId thay bằng tin thật;
 *   lỗi → "Gửi lỗi", bấm gửi lại cùng clientMessageId. Ảnh / thoại upload thẳng Cloudinary trước khi gửi.
 * - Đã đọc: mở và khi có tin mới → POST .../read (debounce 1 giây); read-receipts → "Đã xem".
 * - Đang gõ: SEND /app/chats.typing {conversationId, typing} tối đa 1 lần / 3 giây; nhận /user/queue/typing → "Đang
 *   gõ…" tự ẩn sau 5 giây.
 * - Nhấn giữ tin: Sao chép (TEXT, qua bảng chia sẻ của hệ thống), Thu hồi (tin của mình), Báo cáo (tin người khác).
 * - App quay lại foreground → tải lại tin mới nhất.
 */
const EMPTY: PendingMessage[] = [];
const TYPING_SEND_MS = 3000;
const TYPING_SHOW_MS = 5000;
const READ_DEBOUNCE_MS = 1000;
export const TYPING_DESTINATION = '/app/chats.typing';

function friendOnline(client: QueryClient, userId: string | undefined): boolean {
  if (!userId) {
    return false;
  }
  for (const [, data] of client.getQueriesData<{ pages: FriendPage[] }>({ queryKey: socialKeys.friendsAll })) {
    const f = data?.pages?.flatMap((p) => p.items ?? []).find((x: Friend) => x.user?.userId === userId);
    if (f) {
      return f.online === true;
    }
  }
  return false;
}

export function ChatScreen() {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const client = useQueryClient();
  const { conversationId: id } = useLocalSearchParams<{ conversationId: string }>();
  const accountId = useSession((s) => s.account?.id ?? null);
  const profile = useMyProfile();
  const myId = profile.data?.userId ?? accountId;
  const conversation = useConversation(id);
  const messages = useMessages(id);
  const pending = useChatStore((s) => (id ? (s.pending[id] ?? EMPTY) : EMPTY));
  const recall = useRecall();
  const markRead = useMarkConversationRead();
  const publish = useSocialPublish();
  const [now] = useState(() => Date.now());
  const [typing, setTyping] = useState(false);
  const typingTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const lastTypingSent = useRef(0);
  const [action, setAction] = useState<DisplayMessage | null>(null);
  const [reportId, setReportId] = useState<string | null>(null);
  const [viewer, setViewer] = useState<string | null>(null);

  const other = conversation.data?.otherUser;
  const canSend = conversation.data?.canSend !== false;
  const server = useMemo(
    () => [...(messages.data?.pages ?? []).flatMap((p) => p.items ?? [])].sort((a, b) => (b.seq ?? 0) - (a.seq ?? 0)),
    [messages.data],
  );
  const display = useMemo(() => mergeWithPending(server, pending), [server, pending]);
  const rows = useMemo(() => chatRows(display, now), [display, now]);
  const seenId = myId ? seenMessageId(server, myId, conversation.data?.otherReadSeq ?? 0) : null;
  const newestSeq = server[0]?.seq ?? 0;

  // Hội thoại đang mở: tin mới không tăng unread
  useEffect(() => {
    if (!id) {
      return;
    }
    useChatStore.getState().setActive(id);
    return () => useChatStore.getState().setActive(null);
  }, [id]);

  // Đã đọc (debounce 1 giây)
  const { mutate: mutateRead } = markRead;
  useEffect(() => {
    if (!id || newestSeq <= 0) {
      return;
    }
    const timer = setTimeout(() => mutateRead({ id, seq: newestSeq }), READ_DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [id, newestSeq, mutateRead]);

  // Quay lại foreground: tải lại tin mới nhất (lấp khoảng mất kết nối)
  const { refetch } = messages;
  useEffect(() => {
    const sub = AppState.addEventListener('change', (s) => {
      if (s === 'active') {
        void refetch();
      }
    });
    return () => sub.remove();
  }, [refetch]);

  // Đang gõ của người kia
  useSocialSubscription(TYPING_QUEUE, (body) => {
    const e = (body ?? {}) as TypingEvent;
    if (e.conversationId !== id || e.userId === myId) {
      return;
    }
    if (typingTimer.current) {
      clearTimeout(typingTimer.current);
    }
    setTyping(e.typing !== false);
    typingTimer.current = setTimeout(() => setTyping(false), TYPING_SHOW_MS);
  });
  useEffect(
    () => () => {
      if (typingTimer.current) {
        clearTimeout(typingTimer.current);
      }
    },
    [],
  );

  const sendTyping = () => {
    const at = Date.now();
    if (!id || at - lastTypingSent.current < TYPING_SEND_MS) {
      return;
    }
    lastTypingSent.current = at;
    const body: TypingRequest = { conversationId: id, typing: true };
    publish(TYPING_DESTINATION, body);
  };

  const submit = useCallback(
    (p: PendingMessage) => {
      sendPending(client, p, myId).catch((e: unknown) => {
        if (isApiError(e) && !e.isNetwork) {
          toast.error(getErrorMessage(e));
        }
      });
    },
    [client, myId],
  );

  const enqueue = (type: MessageType, extra: Partial<PendingMessage>) => {
    if (!id) {
      return;
    }
    const p: PendingMessage = {
      clientMessageId: uuidv4(),
      conversationId: id,
      type,
      status: type === 'TEXT' || type === 'ROUTE' ? 'sending' : 'uploading',
      createdAt: new Date().toISOString(),
      ...extra,
    };
    useChatStore.getState().addPending(p);
    submit(p);
  };

  const retry = (m: DisplayMessage) => {
    if (m.pending) {
      const p = { ...m.pending, status: 'sending' as const };
      useChatStore.getState().updatePending(p.conversationId, p.clientMessageId, {
        status: p.mediaPublicId || p.type === 'TEXT' ? 'sending' : 'uploading',
      });
      submit(p);
    }
  };

  // TODO: thu nhỏ ảnh về cạnh dài 1600 px cần expo-image-manipulator (chưa có trong danh sách thư viện) → tạm nén chất lượng 0,7
  const pickImage = async (camera: boolean) => {
    if (camera) {
      const permission = await requestCameraPermissionsAsync();
      if (!permission.granted) {
        toast.error(t('social.chat.cameraDenied'));
        return;
      }
    }
    const options = { mediaTypes: ['images' as const], quality: 0.7 };
    const result = camera ? await launchCameraAsync(options) : await launchImageLibraryAsync(options);
    const asset = result.canceled ? undefined : result.assets[0];
    if (asset) {
      enqueue('IMAGE', { localUri: asset.uri });
    }
  };

  const doRecall = async (m: DisplayMessage) => {
    setAction(null);
    if (!m.id) {
      return;
    }
    try {
      await recall.mutateAsync(m.id);
    } catch (e) {
      toast.error(getErrorMessage(e));
    }
  };

  const renderRow = ({ item }: { item: ChatRow }) => {
    if (item.kind === 'day') {
      return (
        <Text variant="caption" align="center" style={styles.day} testID="day-separator">
          {item.day.kind === 'date' ? item.day.text : t(`social.chat.${item.day.kind}`)}
        </Text>
      );
    }
    const mine = !!myId && (item.message.senderId === myId || !!(item.message as DisplayMessage).pending);
    return (
      <MessageBubble
        message={item.message as DisplayMessage}
        mine={mine}
        seen={item.message.id !== undefined && item.message.id === seenId}
        onLongPress={setAction}
        onRetry={retry}
        onOpenImage={setViewer}
      />
    );
  };

  const header = (
    <View style={styles.header}>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={t('common.back')}
        onPress={() => (router.canGoBack() ? router.back() : router.replace('/social/chat'))}
        style={styles.iconBtn}
        testID="chat-back"
      >
        <Icon name="back" />
      </Pressable>
      <Pressable
        accessibilityRole="button"
        onPress={() =>
          other?.userId && router.push({ pathname: '/social/friend/[userId]', params: { userId: other.userId } })
        }
        style={styles.headerUser}
        testID="chat-header-user"
      >
        <Avatar
          name={other?.displayName}
          uri={other?.avatarUrl}
          size={36}
          online={friendOnline(client, other?.userId) || undefined}
        />
        <View style={styles.flex}>
          <Text style={styles.headerName} numberOfLines={1}>
            {other?.displayName ?? ''}
          </Text>
          {friendOnline(client, other?.userId) ? (
            <Text variant="caption" color={colors.success}>
              {t('social.chat.online')}
            </Text>
          ) : null}
        </View>
      </Pressable>
    </View>
  );

  let body;
  if (messages.isPending || conversation.isPending) {
    body = <ActivityIndicator style={styles.flex} color={colors.primary} />;
  } else if (conversation.isError) {
    body = (
      <ErrorState
        title={t('social.chat.loadError')}
        message={getErrorMessage(conversation.error)}
        actionLabel={t('common.retry')}
        onAction={() => void conversation.refetch()}
      />
    );
  } else {
    body = (
      <FlatList
        inverted
        data={rows}
        keyExtractor={(r) => r.key}
        renderItem={renderRow}
        onEndReachedThreshold={0.3}
        onEndReached={() => {
          if (messages.hasNextPage && !messages.isFetchingNextPage) {
            void messages.fetchNextPage();
          }
        }}
        ListFooterComponent={
          messages.isFetchingNextPage ? <ActivityIndicator color={colors.muted} style={styles.more} /> : undefined
        }
        contentContainerStyle={styles.list}
        keyboardShouldPersistTaps="handled"
        testID="chat-list"
      />
    );
  }

  const mineAction = action && myId && action.senderId === myId;
  return (
    <SafeAreaView style={styles.safe} edges={['top', 'bottom']}>
      <KeyboardAvoidingView style={styles.flex} behavior="height">
        {header}
        {body}
        {typing ? <TypingIndicator name={other?.displayName ?? ''} /> : null}
        <Composer
          canSend={canSend}
          onSendText={(text) => enqueue('TEXT', { content: text })}
          onTyping={sendTyping}
          onPickImage={() => void pickImage(false)}
          onTakePhoto={() => void pickImage(true)}
          voice={
            <VoiceRecorderButton
              onRecorded={(uri, seconds) => enqueue('VOICE', { localUri: uri, mediaDurationSeconds: seconds })}
            />
          }
        />
      </KeyboardAvoidingView>

      <Sheet visible={action !== null} onClose={() => setAction(null)} testID="message-actions">
        {action?.type === 'TEXT' && action.content ? (
          <Button
            title={t('social.chat.copy')}
            variant="secondary"
            onPress={() => {
              const text = action.content ?? '';
              setAction(null);
              void Share.share({ message: text });
            }}
            testID="action-copy"
          />
        ) : null}
        {mineAction ? (
          <Button
            title={t('social.chat.recall')}
            variant="danger-outline"
            onPress={() => action && void doRecall(action)}
            testID="action-recall"
          />
        ) : action ? (
          <Button
            title={t('social.chat.report')}
            variant="danger-outline"
            onPress={() => {
              setReportId(action.id ?? null);
              setAction(null);
            }}
            testID="action-report"
          />
        ) : null}
      </Sheet>
      {reportId ? (
        <ReportSheet visible type="REPORT_MESSAGE" targetId={reportId} onClose={() => setReportId(null)} />
      ) : null}
      <ImageViewer uri={viewer} onClose={() => setViewer(null)} />
    </SafeAreaView>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    safe: { flex: 1, backgroundColor: colors.paper },
    flex: { flex: 1 },
    header: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.xs,
      paddingHorizontal: spacing.sm,
      height: sizes.header,
      borderBottomWidth: sizes.border,
      borderBottomColor: colors.line,
      backgroundColor: colors.surface,
    },
    headerUser: { flex: 1, flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    headerName: { fontFamily: fonts.semibold, fontSize: fontSizes.lg, color: colors.ink },
    iconBtn: { width: sizes.touch, height: sizes.touch, alignItems: 'center', justifyContent: 'center' },
    list: { paddingVertical: spacing.md },
    day: { marginVertical: spacing.sm },
    more: { margin: spacing.md },
  });
