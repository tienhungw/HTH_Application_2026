import { useState } from 'react';
import { router } from 'expo-router';
import { StyleSheet, View } from 'react-native';
import { Controller, useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useTranslation } from 'react-i18next';
import { Button, Header, Input, Screen, Text } from '@/components/ui';
import { fonts, fontSizes, spacing } from '@/constants/theme';
import { FormError } from '../components/AuthParts';
import { applyServerErrors } from '../form';
import { useForgotPassword } from '../hooks';
import { forgotSchema, type ForgotForm } from '../schemas';
import { useTheme } from '@/hooks/useTheme';

/**
 * A5 Quên mật khẩu (A5-Forgot.dc.html): email hoặc số điện thoại → POST /auth/password/forgot → A6 (verify-otp,
 * purpose RESET_PASSWORD). Ghi chú dưới cùng: tài khoản Google/Facebook cũng đặt mật khẩu lần đầu ở đây.
 */
export function ForgotPasswordScreen() {
  const styles = useStyles();
  const { t } = useTranslation();
  const forgot = useForgotPassword();
  const [formError, setFormError] = useState<string | null>(null);
  const {
    control,
    handleSubmit,
    setError,
    formState: { isValid },
  } = useForm<ForgotForm>({
    mode: 'onTouched',
    resolver: zodResolver(forgotSchema),
    defaultValues: { identifier: '' },
  });

  const onSubmit = handleSubmit(async ({ identifier }) => {
    setFormError(null);
    try {
      const sent = await forgot.mutateAsync({ identifier: identifier.trim() });
      router.push({
        pathname: '/(auth)/verify-otp',
        params: {
          purpose: 'RESET_PASSWORD',
          identifier: identifier.trim(),
          maskedEmail: sent.maskedEmail ?? '',
          resendIn: String(sent.resendAvailableInSeconds ?? 0),
          expiresIn: String(sent.otpExpiresInSeconds ?? 0),
        },
      });
    } catch (e) {
      setFormError(applyServerErrors(e, setError, ['identifier']));
    }
  });

  return (
    <Screen
      header={<Header />}
      scroll
      edges={['top', 'bottom']}
      contentStyle={styles.content}
      footer={
        <Button
          title={t('auth.forgot.submit')}
          size="lg"
          disabled={!isValid}
          loading={forgot.isPending}
          onPress={onSubmit}
          testID="forgot-submit"
        />
      }
    >
      <View style={styles.heading}>
        <Text variant="h1" accessibilityRole="header">
          {t('auth.forgot.title')}
        </Text>
        <Text style={styles.subtitle}>{t('auth.forgot.description')}</Text>
      </View>
      <Controller
        control={control}
        name="identifier"
        render={({ field, fieldState }) => (
          <Input
            floating
            label={t('auth.forgot.identifier')}
            value={field.value}
            onChangeText={field.onChange}
            onBlur={field.onBlur}
            error={fieldState.error?.message}
            autoCapitalize="none"
            keyboardType="email-address"
            autoComplete="username"
            testID="forgot-identifier"
          />
        )}
      />
      <FormError message={formError} />
    </Screen>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    content: { gap: spacing.lg, paddingBottom: spacing.lg },
    heading: { gap: spacing.sm, marginTop: spacing.sm, marginBottom: spacing.sm },
    subtitle: {
      fontFamily: fonts.regular,
      fontSize: fontSizes.lg,
      lineHeight: fontSizes.lg * 1.4,
      color: colors.muted,
    },
  });
}
