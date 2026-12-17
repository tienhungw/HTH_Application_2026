import { useEffect } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Text } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { useLiveRun } from '@/stores/liveRun';

/**
 * Banner SOS (States.dc.html): khối đỏ cố định "Đã gửi SOS…" + nút trắng "Tôi đã an toàn" (mở SosSheet).
 * Tự động (bỏ lỡ đủ lần cảnh báo, SOS_SENT source AUTO_HEART_RATE hoặc alertPhase SOS_SENT) / do người dùng giữ nút.
 */
export function SosBanner({ onSafe }: { onSafe: () => void }) {
  const { colors } = useTheme();
  const styles = createStyles(colors);

  const { t } = useTranslation();
  const sos = useLiveRun((s) => s.sos);
  if (!sos) {
    return null;
  }
  return (
    <View style={styles.sos} accessibilityRole="alert" testID="sos-banner">
      <Text variant="bodySm" color={colors.white} style={styles.sosText}>
        {sos.auto ? t('run.sos.bannerAuto') : t('run.sos.banner')}
      </Text>
      <Pressable accessibilityRole="button" onPress={onSafe} style={styles.safe} testID="sos-banner-safe">
        <Text style={styles.safeText}>{t('run.sos.safe')}</Text>
      </Pressable>
    </View>
  );
}

const INTEGRITY_HIDE_MS = 8000;

/** INTEGRITY_WARNING: dải vàng nhẹ (States.dc.html) hiện data.message, tự ẩn sau 8 giây; KHÔNG dừng buổi chạy. */
export function IntegrityBanner() {
  const { colors } = useTheme();
  const styles = createStyles(colors);

  const integrity = useLiveRun((s) => s.integrity);
  const clear = useLiveRun((s) => s.clearIntegrity);
  const at = integrity?.at;
  useEffect(() => {
    if (at === undefined) {
      return;
    }
    const timer = setTimeout(clear, INTEGRITY_HIDE_MS);
    return () => clearTimeout(timer);
  }, [at, clear]);
  if (!integrity) {
    return null;
  }
  return (
    <View style={styles.integrity} accessibilityRole="alert" testID="integrity-banner">
      <Text variant="label" weight="regular" color={colors.warnText}>
        {integrity.message}
      </Text>
    </View>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    sos: {
      marginHorizontal: spacing.screen,
      marginTop: spacing.xs,
      backgroundColor: colors.danger,
      borderRadius: radius.input,
      paddingVertical: spacing.md + spacing.xxs,
      paddingHorizontal: spacing.lg,
      gap: spacing.sm + spacing.xxs,
    },
    sosText: { lineHeight: 22 },
    safe: {
      alignSelf: 'flex-start',
      minHeight: sizes.touch,
      paddingHorizontal: spacing.lg,
      borderRadius: radius.sm,
      backgroundColor: colors.white,
      justifyContent: 'center',
    },
    safeText: { fontFamily: fonts.bold, fontSize: fontSizes.md, color: colors.dangerText },
    integrity: {
      marginHorizontal: spacing.screen,
      marginTop: spacing.sm + spacing.xxs,
      borderLeftWidth: 4,
      borderLeftColor: colors.warn,
      backgroundColor: colors.warnSoft,
      paddingVertical: spacing.sm + spacing.xxs,
      paddingHorizontal: spacing.md,
    },
  });
