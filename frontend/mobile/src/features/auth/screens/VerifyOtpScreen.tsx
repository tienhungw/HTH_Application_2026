import { useState } from 'react';
import { router, useLocalSearchParams } from 'expo-router';
import { ActivityIndicator, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Header, Screen, Text, toast } from '@/components/ui';
import { fonts, fontSizes, spacing } from '@/constants/theme';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { FormError } from '../components/AuthParts';
import { OTP_LENGTH, OtpInput } from '../components/OtpInput';
import { ResendTimer } from '../components/ResendTimer';
import { useResendOtp, useVerifyOtp } from '../hooks';
import { AuthError, type OtpPurpose, type VerifyOtpParams } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * A4 / A6 Nhập mã OTP (A4-Otp.dc.html), dùng chung:
 * - REGISTER: POST /auth/register/verify {email, otp} → token → đăng nhập luôn → needsOnboarding (_layout tự chuyển).
 * - RESET_PASSWORD: POST /auth/password/forgot/verify {identifier, otp} → resetToken → A7.
 * Không có nút Xác nhận: đủ 6 số là tự gửi. Gửi lại: POST /auth/otp/resend {identifier, purpose}, đếm ngược theo resendAvailableInSeconds.
 * Lỗi 2007 sai mã, 2008 hết hạn, 2009 sai quá nhiều, 2010 gửi lại sớm (hiện dưới ô); 2017 đã xác thực → về đăng nhập.
 */
const OTP_ERRORS: number[] = [
  AuthError.OTP_INVALID,
  AuthError.OTP_EXPIRED_OR_NOT_FOUND,
  AuthError.OTP_TOO_MANY_ATTEMPTS,
  AuthError.OTP_RESEND_TOO_SOON,
];

export function VerifyOtpScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const params = useLocalSearchParams<VerifyOtpParams>();
  const purpose: OtpPurpose = params.purpose === 'RESET_PASSWORD' ? 'RESET_PASSWORD' : 'REGISTER';
  const identifier = params.identifier ?? '';
  const [maskedEmail, setMaskedEmail] = useState(params.maskedEmail ?? '');
  const [resendIn, setResendIn] = useState(Number(params.resendIn ?? 0) || 0);
  const [restartKey, setRestartKey] = useState(0);
  const [otp, setOtp] = useState('');
  const [otpError, setOtpError] = useState<string | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const verify = useVerifyOtp();
  const resend = useResendOtp();

  const submit = async (code: string) => {
    if (code.length !== OTP_LENGTH || verify.isPending) {
      return;
    }
    setOtpError(null);
    setFormError(null);
    try {
      const result = await verify.mutateAsync({ purpose, identifier, otp: code });
      if (purpose === 'RESET_PASSWORD' && result.resetToken) {
        router.replace({ pathname: '/(auth)/reset-password', params: { resetToken: result.resetToken } });
      }
    } catch (e) {
      if (isApiError(e) && e.code === AuthError.ACCOUNT_ALREADY_VERIFIED) {
        toast.show(t('auth.otp.alreadyVerified'));
        router.replace('/(auth)/login');
        return;
      }
      if (isApiError(e) && typeof e.code === 'number' && OTP_ERRORS.includes(e.code)) {
        setOtpError(e.message || getErrorMessage(e));
        setOtp('');
        return;
      }
      setFormError(getErrorMessage(e));
    }
  };

  const onResend = async () => {
    setOtpError(null);
    try {
      const sent = await resend.mutateAsync({ identifier, purpose });
      if (sent.maskedEmail) {
        setMaskedEmail(sent.maskedEmail);
      }
      setResendIn(sent.resendAvailableInSeconds ?? 0);
      setRestartKey((k) => k + 1);
      setOtp('');
      toast.show(t('auth.otp.resent'));
    } catch (e) {
      setOtpError(getErrorMessage(e));
    }
  };

  const [prefix, suffix] = t('auth.otp.sentTo', { email: '\u0000' }).split('\u0000');
  return (
    <Screen header={<Header />} scroll edges={['top', 'bottom']} contentStyle={styles.content}>
      <View style={styles.heading}>
        <Text variant="h1" accessibilityRole="header">
          {t('auth.otp.title')}
        </Text>
        <Text style={styles.subtitle} testID="otp-description">
          {maskedEmail ? (
            <>
              {prefix}
              <Text style={[styles.subtitle, styles.strong]}>{maskedEmail}</Text>
              {suffix}
            </>
          ) : (
            t('auth.otp.sentToUnknown')
          )}
        </Text>
      </View>
      <View style={styles.otp}>
        <OtpInput
          value={otp}
          onChange={(v) => {
            setOtp(v);
            if (otpError) {
              setOtpError(null);
            }
          }}
          onComplete={submit}
          error={otpError ?? undefined}
          disabled={verify.isPending}
        />
      </View>
      <ResendTimer key={restartKey} seconds={resendIn} onResend={onResend} sending={resend.isPending} />
      {verify.isPending ? (
        <ActivityIndicator color={colors.primary} style={styles.loading} testID="otp-verifying" />
      ) : null}
      <FormError message={formError} />
    </Screen>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    content: { gap: spacing.lg, paddingBottom: spacing.xxxl },
    heading: { gap: spacing.sm, marginTop: spacing.sm },
    subtitle: {
      fontFamily: fonts.regular,
      fontSize: fontSizes.lg,
      lineHeight: fontSizes.lg * 1.45,
      color: colors.muted,
    },
    strong: { fontFamily: fonts.semibold, color: colors.ink },
    otp: { marginTop: spacing.xxl },
    loading: { alignSelf: 'flex-start' },
  });
}
