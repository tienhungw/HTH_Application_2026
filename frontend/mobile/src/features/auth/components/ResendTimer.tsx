import { useEffect, useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Text } from '@/components/ui';
import { fonts, fontSizes, sizes } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';

/**
 * "Gửi lại mã sau 57s" (muted, số giây đậm ink). Hết giờ thì hiện nút "Gửi lại mã".
 * Đếm lại từ đầu sau mỗi lần gửi lại: màn cha đổi `key` để dựng lại component.
 */
export type ResendTimerProps = {
  seconds: number;
  onResend: () => void;
  sending?: boolean;
};

const secs = (s: number) => `${s}s`;

export function ResendTimer({ seconds, onResend, sending = false }: ResendTimerProps) {
  const styles = useStyles();
  const { t } = useTranslation();
  const [left, setLeft] = useState(Math.max(0, Math.ceil(seconds)));

  useEffect(() => {
    if (left <= 0) {
      return;
    }
    const timer = setTimeout(() => setLeft((v) => v - 1), 1000);
    return () => clearTimeout(timer);
  }, [left]);

  if (left > 0) {
    return (
      <View testID="resend-countdown">
        <Text style={styles.muted}>
          {t('auth.otp.resendIn')}
          <Text style={styles.strong}>{secs(left)}</Text>
        </Text>
      </View>
    );
  }
  return (
    <Pressable
      testID="resend-button"
      accessibilityRole="button"
      accessibilityState={{ disabled: sending }}
      disabled={sending}
      onPress={onResend}
      style={styles.link}
    >
      <Text style={styles.linkText}>{t('auth.otp.resend')}</Text>
    </Pressable>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    link: { alignSelf: 'flex-start', minHeight: sizes.touch, justifyContent: 'center' },
    linkText: { color: colors.primary, fontFamily: fonts.semibold, fontSize: fontSizes.lg },
    muted: { fontFamily: fonts.regular, fontSize: fontSizes.lg, color: colors.muted },
    strong: { fontFamily: fonts.bold, fontSize: fontSizes.xl, color: colors.ink },
  });
}
