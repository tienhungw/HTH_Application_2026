import { useEffect, useState } from 'react';
import { Modal, Pressable, StyleSheet, View } from 'react-native';
import { NotificationFeedbackType, notificationAsync } from 'expo-haptics';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useTranslation } from 'react-i18next';
import Svg, { Circle } from 'react-native-svg';
import { Icon, NumberText, Text, toast } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { useLiveRun } from '@/stores/liveRun';
import { useAcknowledgeAlert } from '../hooks';
import { secondsUntil } from '../logic';
import { RunError } from '../types';

/**
 * Cảnh báo nhịp tim (HrAlert.dc.html): Modal toàn màn nền đỏ, che mọi thứ, KHÔNG đóng bằng back hay chạm ra ngoài.
 * Nhịp tim trong vòng đếm ngược tới deadline theo giờ server (bù lệch serverTime − giờ máy).
 * Không hiện "Lần x/y", ngưỡng hay quy tắc tự gửi SOS: người dùng chỉ cần biết phải làm gì.
 * Rung lặp trong vibrateSeconds giây (expo-haptics), dừng khi đóng. Chưa có file âm cảnh báo trong assets nên chỉ rung.
 * "Tôi ổn, tắt cảnh báo" → POST .../heart-rate-alerts/{alertId}/acknowledge; 7010 (cảnh báo không còn) → đóng im lặng.
 */
const VIBRATE_EVERY_MS = 700;
const TICK_MS = 250;
const HR_SIZE = 96;
const RING = 248;
const RING_W = 8;
const RING_R = (RING - RING_W) / 2;
const RING_C = 2 * Math.PI * RING_R;

export function HrAlertOverlay() {
  const { colors } = useTheme();
  const styles = createStyles(colors);

  const { t } = useTranslation();
  const insets = useSafeAreaInsets();
  const alert = useLiveRun((s) => s.activeAlert);
  const offset = useLiveRun((s) => s.clockOffsetMs);
  const closeAlert = useLiveRun((s) => s.closeAlert);
  const acknowledge = useAcknowledgeAlert();
  const [now, setNow] = useState(() => Date.now());

  const alertId = alert?.alertId ?? null;
  const deadline = alert?.deadline ?? null;
  const vibrateSeconds = alert?.vibrateSeconds ?? 0;

  useEffect(() => {
    if (!alertId) {
      return;
    }
    const tick = setInterval(() => setNow(Date.now()), TICK_MS);
    const startedAt = Date.now();
    const buzz = setInterval(() => {
      if (Date.now() - startedAt < vibrateSeconds * 1000) {
        void notificationAsync(NotificationFeedbackType.Error).catch(() => undefined);
      }
    }, VIBRATE_EVERY_MS);
    void notificationAsync(NotificationFeedbackType.Error).catch(() => undefined);
    return () => {
      clearInterval(tick);
      clearInterval(buzz);
    };
  }, [alertId, vibrateSeconds]);

  if (!alert || !deadline) {
    return null;
  }
  const left = secondsUntil(deadline, now, offset);
  const total = Math.max(1, alert.vibrateSeconds);
  const ratio = Math.min(1, left / total);

  const onOk = async () => {
    try {
      await acknowledge.mutateAsync(alert.alertId);
      closeAlert(alert.alertId);
    } catch (e) {
      if (isApiError(e) && e.code === RunError.ALERT_NOT_ACTIVE) {
        closeAlert(alert.alertId);
        return;
      }
      toast.error(getErrorMessage(e));
    }
  };

  const dash = RING_C * ratio;

  return (
    <Modal visible transparent={false} animationType="fade" onRequestClose={() => undefined} statusBarTranslucent>
      <View
        style={[styles.root, { paddingTop: insets.top + spacing.xl, paddingBottom: insets.bottom + spacing.xl }]}
        accessibilityRole="alert"
        testID="hr-alert"
      >
        <View style={styles.top}>
          <Icon name="heart" size={sizes.iconSm} color={colors.alertTextSoft} />
          <Text variant="label" weight="semibold" color={colors.alertTextSoft}>
            {t('run.alert.title')}
          </Text>
        </View>

        <View style={styles.center}>
          <View
            style={styles.ring}
            testID="hr-alert-countdown"
            accessibilityLabel={t('run.alert.seconds', { count: left })}
          >
            <Svg width={RING} height={RING} style={StyleSheet.absoluteFill}>
              <Circle
                cx={RING / 2}
                cy={RING / 2}
                r={RING_R}
                stroke={colors.onAlertTrack}
                strokeWidth={RING_W}
                fill="none"
              />
              <Circle
                cx={RING / 2}
                cy={RING / 2}
                r={RING_R}
                stroke={colors.white}
                strokeWidth={RING_W}
                strokeLinecap="round"
                fill="none"
                strokeDasharray={`${dash} ${RING_C}`}
                transform={`rotate(-90 ${RING / 2} ${RING / 2})`}
              />
            </Svg>
            <NumberText
              value={alert.heartRate !== null ? String(alert.heartRate) : '--'}
              size={HR_SIZE}
              weight="semi"
              color={colors.white}
              testID="hr-alert-bpm"
            />
            <Text style={styles.bpm}>{t('run.live.bpm')}</Text>
          </View>
          <Text style={styles.headline} accessibilityRole="header">
            {t('run.alert.headline')}
          </Text>
          <Text style={styles.body} testID="hr-alert-message">
            {t('run.alert.message')}
          </Text>
        </View>

        <Pressable
          accessibilityRole="button"
          onPress={() => void onOk()}
          disabled={acknowledge.isPending}
          style={({ pressed }) => [styles.ok, pressed && styles.pressed]}
          testID="hr-alert-ok"
        >
          <Text style={styles.okText}>{t('run.alert.ok')}</Text>
        </Pressable>
        <Text variant="label" weight="regular" color={colors.alertTextSoft} style={styles.note}>
          {t('run.alert.confirmIn', { count: left })}
        </Text>
      </View>
    </Modal>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    root: { flex: 1, backgroundColor: colors.alertRed, paddingHorizontal: spacing.screen },
    top: { flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: spacing.xs },
    center: { flex: 1, alignItems: 'center', justifyContent: 'center' },
    ring: { width: RING, height: RING, alignItems: 'center', justifyContent: 'center' },
    bpm: { fontFamily: fonts.semibold, fontSize: fontSizes.xl, color: colors.alertTextSoft, marginTop: -spacing.sm },
    headline: {
      fontFamily: fonts.bold,
      fontSize: 28,
      lineHeight: 36,
      color: colors.white,
      textAlign: 'center',
      marginTop: spacing.xxxl,
    },
    body: {
      fontFamily: fonts.regular,
      fontSize: fontSizes.lg,
      lineHeight: 24,
      color: colors.alertTextSoft,
      textAlign: 'center',
      marginTop: spacing.sm,
    },
    ok: {
      minHeight: 60,
      borderRadius: radius.pill,
      backgroundColor: colors.white,
      alignItems: 'center',
      justifyContent: 'center',
    },
    pressed: { opacity: 0.85 },
    okText: { fontFamily: fonts.bold, fontSize: fontSizes.xl, color: colors.dangerText },
    note: { marginTop: spacing.md, textAlign: 'center' },
  });
