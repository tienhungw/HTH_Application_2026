import { useState } from 'react';
import { router } from 'expo-router';
import { StyleSheet, View } from 'react-native';
import { Controller, useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useTranslation } from 'react-i18next';
import { Button, Header, Input, Screen, Text } from '@/components/ui';
import { fonts, fontSizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { FormError, TextLink } from '../components/AuthParts';
import { applyServerErrors } from '../form';
import { useLogin, useResendOtp } from '../hooks';
import { loginSchema, isEmail, type LoginForm } from '../schemas';
import { AuthError } from '../types';

/**
 * A2 Đăng nhập bằng Email (mở từ A1): "Email hoặc số điện thoại" + mật khẩu → POST /auth/login. Google / Facebook nằm
 * ở A1. Lỗi: 2003 dưới form; 2004 → tự gửi lại OTP rồi sang A4 với email; 2005, 2006, 2024–2028, 2034 →
 * message server. Thành công: _layout tự chuyển theo session.status (needsOnboarding / signedIn).
 */
export function LoginScreen() {
  const styles = useStyles();
  const { t } = useTranslation();
  const login = useLogin();
  const resendOtp = useResendOtp();
  const [formError, setFormError] = useState<string | null>(null);
  const [resending, setResending] = useState(false);

  const {
    control,
    handleSubmit,
    setError,
    formState: { isValid },
  } = useForm<LoginForm>({
    mode: 'onTouched',
    resolver: zodResolver(loginSchema),
    defaultValues: { identifier: '', password: '' },
  });

  // 2004: tài khoản chưa xác thực email → gửi lại OTP rồi sang A4. API xác thực cần email (VerifyRegistrationRequest),
  // nên nếu người dùng đăng nhập bằng số điện thoại thì nhắc đăng nhập bằng email.
  const goVerify = async (identifier: string) => {
    if (!isEmail(identifier)) {
      setFormError(t('auth.login.unverifiedPhone'));
      return;
    }
    const email = identifier.trim();
    setResending(true);
    try {
      const sent = await resendOtp.mutateAsync({ identifier: email, purpose: 'REGISTER' });
      router.push({
        pathname: '/(auth)/verify-otp',
        params: {
          purpose: 'REGISTER',
          identifier: email,
          maskedEmail: sent.maskedEmail ?? '',
          resendIn: String(sent.resendAvailableInSeconds ?? 0),
          expiresIn: String(sent.otpExpiresInSeconds ?? 0),
        },
      });
    } catch (e) {
      // 2010: vừa gửi gần đây, mã cũ vẫn dùng được → vẫn sang A4 để nhập
      if (isApiError(e) && e.code === AuthError.OTP_RESEND_TOO_SOON) {
        router.push({ pathname: '/(auth)/verify-otp', params: { purpose: 'REGISTER', identifier: email } });
      } else {
        setFormError(getErrorMessage(e));
      }
    } finally {
      setResending(false);
    }
  };

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null);
    try {
      await login.mutateAsync({ identifier: values.identifier.trim(), password: values.password });
    } catch (e) {
      if (isApiError(e) && e.code === AuthError.ACCOUNT_NOT_VERIFIED) {
        await goVerify(values.identifier);
        return;
      }
      setFormError(applyServerErrors(e, setError, ['identifier', 'password']));
    }
  });

  return (
    <Screen
      header={<Header />}
      scroll
      edges={['top', 'bottom']}
      contentStyle={styles.content}
      footer={
        <View style={styles.footer}>
          <Text style={styles.muted}>{t('auth.login.noAccount')} </Text>
          <TextLink size={fontSizes.lg} onPress={() => router.replace('/(auth)/register')} testID="login-register">
            {t('auth.login.createAccount')}
          </TextLink>
        </View>
      }
    >
      <Text variant="h1" accessibilityRole="header" style={styles.title}>
        {t('auth.login.title')}
      </Text>
      <Controller
        control={control}
        name="identifier"
        render={({ field, fieldState }) => (
          <Input
            floating
            required
            label={t('auth.login.identifier')}
            value={field.value}
            onChangeText={field.onChange}
            onBlur={field.onBlur}
            error={fieldState.error?.message}
            autoCapitalize="none"
            autoComplete="username"
            keyboardType="email-address"
            testID="login-identifier"
          />
        )}
      />
      <Controller
        control={control}
        name="password"
        render={({ field, fieldState }) => (
          <Input
            floating
            required
            label={t('auth.login.password')}
            password
            value={field.value}
            onChangeText={field.onChange}
            onBlur={field.onBlur}
            error={fieldState.error?.message}
            autoComplete="current-password"
            testID="login-password"
          />
        )}
      />
      <FormError message={formError} />
      <Button
        title={t('auth.login.submit')}
        size="lg"
        disabled={!isValid}
        loading={login.isPending || resending}
        onPress={onSubmit}
        testID="login-submit"
      />
      <TextLink
        align="center"
        size={fontSizes.lg}
        onPress={() => router.push('/(auth)/forgot-password')}
        testID="login-forgot"
      >
        {t('auth.login.forgot')}
      </TextLink>
    </Screen>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    content: { gap: spacing.lg, paddingBottom: spacing.xxl },
    title: { marginTop: spacing.sm, marginBottom: spacing.sm },
    footer: { flexDirection: 'row', justifyContent: 'center', alignItems: 'center', flexWrap: 'wrap' },
    muted: { fontFamily: fonts.regular, fontSize: fontSizes.lg, color: colors.muted },
  });
}
