import { useState } from 'react';
import { ActivityIndicator, Image, Modal, Pressable, StyleSheet, TextInput, View } from 'react-native';
import { router } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { RouteThumbnail, decodePolyline, toPosition } from '@/components/map';
import { Avatar, Icon, Text } from '@/components/ui';
import { fonts, fontSizes, radius, shadows, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { formatDistance, formatDuration, formatPace } from '@/utils/format';
import { vnDayMonth, vnHourMinute } from '@/utils/vnTime';
import { conversationTime, lastMessagePreview } from '../logic';
import type { DisplayMessage } from '../store';
import { SOCIAL_LIMITS, type ChatMessage, type Conversation } from '../types';
import { playVoice, useVoicePlayback } from '../voice';
import { InviteMessageCard } from './InviteMessageCard';

/**
 * Các khối chat (F2, F3; F3-Chat.dc.html; D14 không có gọi thoại / video).
 */

// ---------- F2 ----------

export function ConversationRow({
  conversation,
  myId,
  now,
  onPress,
}: {
  conversation: Conversation;
  myId: string | null;
  now: number;
  onPress: () => void;
}) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const other = conversation.otherUser;
  const unread = conversation.unreadCount ?? 0;
  const at = conversation.lastMessageAt ?? conversation.lastMessage?.createdAt;
  const time = at ? conversationTime(at, now) : null;
  const preview = lastMessagePreview(conversation.lastMessage, myId, (k) => t(`social.chat.preview.${k}`));
  return (
    <Pressable
      accessibilityRole="button"
      onPress={onPress}
      style={styles.convRow}
      testID={`conversation-${conversation.id}`}
    >
      <Avatar name={other?.displayName} uri={other?.avatarUrl} />
      <View style={styles.flex}>
        <Text variant="body" weight={unread > 0 ? 'bold' : 'semibold'} numberOfLines={1}>
          {other?.displayName ?? ''}
        </Text>
        <Text
          variant="bodySm"
          color={unread > 0 ? colors.ink : colors.muted}
          numberOfLines={1}
          testID={`conversation-preview-${conversation.id}`}
        >
          {preview}
        </Text>
      </View>
      <View style={styles.convMeta}>
        {time ? (
          <Text variant="caption">{time.kind === 'yesterday' ? t('social.chat.yesterday') : time.text}</Text>
        ) : null}
        {unread > 0 ? (
          <View style={styles.unread} testID={`conversation-unread-${conversation.id}`}>
            <Text style={styles.unreadText}>{unread > 99 ? '99+' : String(unread)}</Text>
          </View>
        ) : null}
      </View>
    </Pressable>
  );
}

// ---------- F3: các loại tin ----------

/** Thẻ buổi chạy (ROUTE, U12): ảnh tuyến từ polyline, km · thời gian, "Ngày dd/MM lúc HH:mm" · nhịp độ. */
export function RouteMessageCard({ message, mine }: { message: ChatMessage; mine: boolean }) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const r = message.route;
  if (!r) {
    return null;
  }
  const coords = r.polyline ? decodePolyline(r.polyline).map(toPosition) : [];
  // TODO(api): chưa có cờ đánh dấu tin tự động sau lịch hẹn → chưa hiện dòng "Tự động chia sẻ sau lịch hẹn" (U12)
  return (
    <Pressable
      accessibilityRole="button"
      onPress={() => r.runId && router.push({ pathname: '/run/[runId]', params: { runId: r.runId } })}
      style={[styles.routeCard, mine && styles.routeMine]}
      testID={`route-message-${message.id ?? message.clientMessageId}`}
    >
      <RouteThumbnail coordinates={coords} size={72} testID="route-message-thumb" />
      <View style={styles.flex}>
        <Text variant="body" weight="bold">
          {`${formatDistance(r.distanceMeters ?? 0)} · ${formatDuration(r.durationSeconds ?? 0)}`}
        </Text>
        <Text variant="caption" testID="route-message-when">
          {r.startedAt
            ? t('social.chat.routeWhen', { date: vnDayMonth(r.startedAt), time: vnHourMinute(r.startedAt) })
            : ''}
          {r.averagePaceSecondsPerKm ? ` · ${formatPace(r.averagePaceSecondsPerKm)} ${t('common.paceUnit')}` : ''}
        </Text>
      </View>
    </Pressable>
  );
}

export function VoiceMessage({ id, url, seconds, mine }: { id: string; url: string; seconds: number; mine: boolean }) {
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const playing = useVoicePlayback((s) => s.playingId === id);
  const position = useVoicePlayback((s) => (s.playingId === id ? s.position : 0));
  const duration = useVoicePlayback((s) => (s.playingId === id && s.duration > 0 ? s.duration : seconds));
  const ratio = duration > 0 ? Math.min(1, position / duration) : 0;
  const fg = mine ? colors.white : colors.ink;
  return (
    <View style={styles.voice} testID={`voice-${id}`}>
      <Pressable
        accessibilityRole="button"
        onPress={() => void playVoice(id, url)}
        hitSlop={8}
        testID={`voice-play-${id}`}
      >
        <Icon name={playing ? 'pause' : 'play'} color={fg} />
      </Pressable>
      <View style={[styles.voiceTrack, mine && styles.voiceTrackMine]}>
        <View style={[styles.voiceFill, { width: `${Math.round(ratio * 100)}%`, backgroundColor: fg }]} />
      </View>
      <Text style={[styles.voiceTime, { color: fg }]}>{formatDuration(Math.round(playing ? position : seconds))}</Text>
    </View>
  );
}

export function ImageViewer({ uri, onClose }: { uri: string | null; onClose: () => void }) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = createStyles(colors);
  return (
    <Modal visible={uri !== null} transparent animationType="fade" onRequestClose={onClose} statusBarTranslucent>
      <View style={styles.viewer} testID="image-viewer">
        {uri ? <Image source={{ uri }} style={styles.viewerImage} resizeMode="contain" /> : null}
        <Pressable
          accessibilityRole="button"
          accessibilityLabel={t('common.close')}
          onPress={onClose}
          style={styles.viewerClose}
          testID="image-viewer-close"
        >
          <Icon name="close" color={colors.white} />
        </Pressable>
      </View>
    </Modal>
  );
}

export type MessageBubbleProps = {
  message: DisplayMessage;
  mine: boolean;
  seen: boolean;
  onLongPress: (m: DisplayMessage) => void;
  onRetry: (m: DisplayMessage) => void;
  onOpenImage: (uri: string) => void;
};

/** Một tin: chữ / ảnh / thoại / thẻ buổi chạy / đã thu hồi; tin của mình: "Đang gửi", "Gửi lỗi – bấm để gửi lại", "Đã xem". */
export function MessageBubble({ message, mine, seen, onLongPress, onRetry, onOpenImage }: MessageBubbleProps) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const pending = message.pending;
  const failed = pending?.status === 'failed';
  const key = message.id ?? message.clientMessageId ?? '';
  let body;
  if (message.recalled) {
    body = (
      <Text variant="bodySm" color={colors.muted} style={styles.recalled} testID={`recalled-${key}`}>
        {t('social.chat.recalled')}
      </Text>
    );
  } else if (message.type === 'IMAGE' && message.mediaUrl) {
    body = (
      <Pressable onPress={() => onOpenImage(message.mediaUrl as string)} disabled={!!pending} testID={`image-${key}`}>
        <Image source={{ uri: message.mediaUrl }} style={[styles.image, pending && styles.imagePending]} />
        {pending && pending.status !== 'failed' ? (
          <ActivityIndicator style={styles.imageSpinner} color={colors.white} />
        ) : null}
      </Pressable>
    );
  } else if (message.type === 'VOICE' && message.mediaUrl) {
    body = <VoiceMessage id={key} url={message.mediaUrl} seconds={message.mediaDurationSeconds ?? 0} mine={mine} />;
  } else if (message.type === 'ROUTE') {
    body = <RouteMessageCard message={message} mine={mine} />;
  } else if (message.type === 'INVITE') {
    body = <InviteMessageCard message={message} mine={mine} />;
  } else {
    body = (
      <Text variant="bodySm" color={mine ? colors.white : colors.ink}>
        {message.content ?? ''}
      </Text>
    );
  }
  const plain = message.type === 'TEXT' || message.type === 'VOICE' || message.recalled;
  return (
    <View style={[styles.msgRow, mine ? styles.right : styles.left]}>
      <Pressable
        onLongPress={() => !pending && !message.recalled && onLongPress(message)}
        onPress={failed ? () => onRetry(message) : undefined}
        delayLongPress={350}
        style={[
          plain && styles.bubble,
          plain && (mine ? styles.bubbleMine : styles.bubbleOther),
          message.recalled && styles.bubbleRecalled,
        ]}
        testID={`message-${key}`}
      >
        {body}
      </Pressable>
      <View style={styles.msgMeta}>
        {message.createdAt ? <Text variant="caption">{vnHourMinute(message.createdAt)}</Text> : null}
        {pending ? (
          <Text variant="caption" color={failed ? colors.dangerText : colors.muted} testID={`status-${key}`}>
            {failed
              ? t('social.chat.failed')
              : pending.status === 'uploading'
                ? t('social.chat.uploading')
                : t('social.chat.sending')}
          </Text>
        ) : seen ? (
          <Text variant="caption" testID="message-seen">
            {t('social.chat.seen')}
          </Text>
        ) : null}
      </View>
    </View>
  );
}

// ---------- F3: soạn tin, đang gõ ----------

/** "Đang gõ…": tự ẩn sau 5 giây không có tín hiệu mới (màn quản lý mốc thời gian). */
export function TypingIndicator({ name }: { name: string }) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = createStyles(colors);
  return (
    <Text variant="caption" style={styles.typing} testID="typing-indicator">
      {t('social.chat.typing', { name })}
    </Text>
  );
}

export type ComposerProps = {
  canSend: boolean;
  onSendText: (text: string) => void;
  onTyping: () => void;
  onPickImage: () => void;
  onTakePhoto: () => void;
  voice: React.ReactNode;
};

/** Ô soạn: tự giãn tối đa 5 dòng, nút gửi chỉ bật khi có chữ; khóa khi canSend = false. */
export function Composer({ canSend, onSendText, onTyping, onPickImage, onTakePhoto, voice }: ComposerProps) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = createStyles(colors);
  const [text, setText] = useState('');
  const [height, setHeight] = useState<number>(sizes.touch);
  if (!canSend) {
    return (
      <View style={styles.composerLocked} testID="composer-locked">
        <Text variant="bodySm" color={colors.muted} align="center">
          {t('social.chat.cannotSend')}
        </Text>
      </View>
    );
  }
  const trimmed = text.trim();
  return (
    <View style={styles.composer}>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={t('social.chat.pickImage')}
        onPress={onPickImage}
        style={styles.iconBtn}
        testID="composer-image"
      >
        <Icon name="image" />
      </Pressable>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={t('social.chat.takePhoto')}
        onPress={onTakePhoto}
        style={styles.iconBtn}
        testID="composer-camera"
      >
        <Icon name="camera" />
      </Pressable>
      <TextInput
        value={text}
        onChangeText={(v) => {
          setText(v);
          if (v.trim()) {
            onTyping();
          }
        }}
        multiline
        maxLength={SOCIAL_LIMITS.messageMax}
        placeholder={t('social.chat.placeholder')}
        placeholderTextColor={colors.offline}
        onContentSizeChange={(e) =>
          setHeight(Math.min(MAX_INPUT, Math.max(sizes.touch, e.nativeEvent.contentSize.height + spacing.md)))
        }
        style={[styles.input, { height }]}
        accessibilityLabel={t('social.chat.placeholder')}
        testID="composer-input"
      />
      {trimmed ? (
        <Pressable
          accessibilityRole="button"
          accessibilityLabel={t('social.chat.send')}
          onPress={() => {
            onSendText(trimmed);
            setText('');
            setHeight(sizes.touch);
          }}
          style={[styles.iconBtn, styles.send]}
          testID="composer-send"
        >
          <Icon name="send" color={colors.white} />
        </Pressable>
      ) : (
        voice
      )}
    </View>
  );
}

const LINE_H = fontSizes.lg * 1.4;
const MAX_INPUT = Math.round(LINE_H * 5 + spacing.md);

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    flex: { flex: 1, minWidth: 0 },
    convRow: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      paddingVertical: spacing.md,
      paddingHorizontal: spacing.screen,
      borderBottomWidth: sizes.border,
      borderBottomColor: colors.line,
    },
    convMeta: { alignItems: 'flex-end', gap: spacing.xs },
    unread: {
      minWidth: 20,
      height: 20,
      paddingHorizontal: 5,
      borderRadius: 10,
      backgroundColor: colors.primary,
      alignItems: 'center',
      justifyContent: 'center',
    },
    unreadText: { fontFamily: fonts.bold, fontSize: 11, color: colors.white },
    msgRow: { paddingHorizontal: spacing.lg, marginVertical: spacing.xxs + 1, maxWidth: '100%' },
    left: { alignItems: 'flex-start' },
    right: { alignItems: 'flex-end' },
    bubble: {
      maxWidth: '80%',
      paddingVertical: spacing.sm + spacing.xxs,
      paddingHorizontal: spacing.md + spacing.xxs,
      borderRadius: radius.cardLg,
    },
    bubbleMine: { backgroundColor: colors.primary, borderBottomRightRadius: spacing.xs },
    bubbleOther: { backgroundColor: colors.surface, borderBottomLeftRadius: spacing.xs, ...shadows.card },
    bubbleRecalled: { backgroundColor: colors.chip },
    recalled: { fontStyle: 'italic' },
    msgMeta: { flexDirection: 'row', gap: spacing.sm, marginTop: spacing.xxs },
    image: { width: 220, height: 220, borderRadius: radius.card, backgroundColor: colors.chip },
    imagePending: { opacity: 0.5 },
    imageSpinner: { position: 'absolute', top: 100, left: 100 },
    voice: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, minWidth: 180 },
    voiceTrack: { flex: 1, height: 4, borderRadius: 2, backgroundColor: colors.disabledBg },
    voiceTrackMine: { backgroundColor: colors.onDarkSoft },
    voiceFill: { height: '100%', borderRadius: 2 },
    voiceTime: { fontFamily: fonts.numberSemi, fontSize: fontSizes.md },
    routeCard: {
      width: 270,
      flexDirection: 'row',
      gap: spacing.md,
      alignItems: 'center',
      padding: spacing.sm + spacing.xxs,
      borderRadius: radius.card,
      backgroundColor: colors.surface,
      ...shadows.card,
    },
    routeMine: { borderWidth: sizes.borderStrong, borderColor: colors.primary },
    viewer: { flex: 1, backgroundColor: colors.ink, justifyContent: 'center' },
    viewerImage: { width: '100%', height: '80%' },
    viewerClose: {
      position: 'absolute',
      top: spacing.xxxl,
      right: spacing.lg,
      width: sizes.touch,
      height: sizes.touch,
      alignItems: 'center',
      justifyContent: 'center',
    },
    typing: { paddingHorizontal: spacing.screen, paddingVertical: spacing.xs, fontStyle: 'italic' },
    composer: {
      flexDirection: 'row',
      alignItems: 'flex-end',
      gap: spacing.xs,
      paddingHorizontal: spacing.sm,
      paddingVertical: spacing.sm,
      borderTopWidth: sizes.border,
      borderTopColor: colors.line,
      backgroundColor: colors.surface,
    },
    composerLocked: {
      padding: spacing.lg,
      borderTopWidth: sizes.border,
      borderTopColor: colors.line,
      backgroundColor: colors.chip,
    },
    iconBtn: {
      width: sizes.touch,
      height: sizes.touch,
      alignItems: 'center',
      justifyContent: 'center',
      borderRadius: radius.pill,
    },
    send: { backgroundColor: colors.primary },
    input: {
      flex: 1,
      minHeight: sizes.touch,
      maxHeight: MAX_INPUT,
      paddingHorizontal: spacing.md,
      paddingVertical: spacing.sm,
      borderRadius: radius.cardLg,
      backgroundColor: colors.paper,
      fontFamily: fonts.regular,
      fontSize: fontSizes.lg,
      color: colors.ink,
    },
  });
