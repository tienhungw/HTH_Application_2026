import { useEffect, useRef, useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { ImpactFeedbackStyle, impactAsync } from 'expo-haptics';
import { useTranslation } from 'react-i18next';
import { Icon, Text } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { formatDuration } from '@/utils/format';
import { SOCIAL_LIMITS } from '../types';
import { useExpoVoiceRecorder, type VoiceRecorderLike } from '../voice';
import { useTheme } from '@/hooks/useTheme';

/**
 * Nhấn GIỮ nút mic để ghi âm (expo-audio, xin quyền micro); tối đa 60 giây (tự dừng và gửi); vuốt lên để hủy; thả tay
 * để gửi; dưới 1 giây thì bỏ.
 */
export type VoiceRecorderButtonProps = {
  onRecorded: (uri: string, durationSeconds: number) => void;
  disabled?: boolean;
  /** Thay recorder (test). */
  recorder?: VoiceRecorderLike;
};

const CANCEL_DISTANCE = 60;

export function VoiceRecorderButton({ onRecorded, disabled = false, recorder }: VoiceRecorderButtonProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const expo = useExpoVoiceRecorder();
  const rec = recorder ?? expo;
  const [recording, setRecording] = useState(false);
  const [elapsed, setElapsed] = useState(0);
  const [cancelling, setCancelling] = useState(false);
  const startedAt = useRef(0);
  const active = useRef(false);
  const cancelRef = useRef(false);
  /** Ngón tay còn giữ nút: thả ra trong lúc đang xin quyền / khởi động thì hủy ngay khi bắt đầu xong. */
  const holding = useRef(false);
  const timer = useRef<ReturnType<typeof setInterval> | null>(null);
  const limit = useRef<ReturnType<typeof setTimeout> | null>(null);

  const clearTimers = () => {
    if (timer.current) clearInterval(timer.current);
    if (limit.current) clearTimeout(limit.current);
    timer.current = null;
    limit.current = null;
  };
  useEffect(() => clearTimers, []);

  const finish = async (send: boolean) => {
    if (!active.current) {
      return;
    }
    active.current = false;
    clearTimers();
    setRecording(false);
    setElapsed(0);
    const seconds = Math.min(SOCIAL_LIMITS.voiceMaxSeconds, Math.round((Date.now() - startedAt.current) / 1000));
    if (!send || cancelRef.current || Date.now() - startedAt.current < SOCIAL_LIMITS.voiceMinSeconds * 1000) {
      await rec.cancel();
      return;
    }
    const uri = await rec.stop();
    if (uri) {
      onRecorded(uri, Math.max(1, seconds));
    }
  };

  const start = async () => {
    if (disabled || active.current) {
      return;
    }
    cancelRef.current = false;
    holding.current = true;
    setCancelling(false);
    const ok = await rec.start();
    if (!ok) {
      return;
    }
    if (!holding.current) {
      await rec.cancel();
      return;
    }
    active.current = true;
    startedAt.current = Date.now();
    setRecording(true);
    void impactAsync(ImpactFeedbackStyle.Light).catch(() => undefined);
    timer.current = setInterval(() => setElapsed(Math.floor((Date.now() - startedAt.current) / 1000)), 250);
    limit.current = setTimeout(() => void finish(true), SOCIAL_LIMITS.voiceMaxSeconds * 1000);
  };

  return (
    <View>
      {recording ? (
        <View style={styles.bubble} testID="voice-recording">
          <View style={styles.dot} />
          <Text style={styles.time}>{formatDuration(elapsed)}</Text>
          <Text variant="caption" color={cancelling ? colors.dangerText : colors.muted}>
            {cancelling ? t('social.chat.voiceRelease') : t('social.chat.voiceSwipe')}
          </Text>
        </View>
      ) : null}
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={t('social.chat.voiceHold')}
        disabled={disabled}
        onPressIn={() => void start()}
        onPressOut={() => {
          holding.current = false;
          void finish(true);
        }}
        onTouchMove={(e) => {
          const up = e.nativeEvent.locationY < -CANCEL_DISTANCE;
          cancelRef.current = up;
          setCancelling(up);
        }}
        style={[styles.mic, recording && styles.micActive]}
        testID="voice-record"
      >
        <Icon name="mic" color={recording ? colors.white : colors.ink} />
      </Pressable>
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    mic: {
      width: sizes.touch,
      height: sizes.touch,
      borderRadius: radius.pill,
      alignItems: 'center',
      justifyContent: 'center',
      backgroundColor: colors.chip,
    },
    micActive: { backgroundColor: colors.danger },
    bubble: {
      position: 'absolute',
      bottom: sizes.touch + spacing.sm,
      right: 0,
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      padding: spacing.sm + spacing.xxs,
      paddingHorizontal: spacing.md,
      borderRadius: radius.pill,
      backgroundColor: colors.surface,
      borderWidth: sizes.border,
      borderColor: colors.line,
      minWidth: 220,
    },
    dot: { width: 10, height: 10, borderRadius: 5, backgroundColor: colors.danger },
    time: { fontFamily: fonts.numberSemi, fontSize: fontSizes.lg, color: colors.ink },
  });
}
