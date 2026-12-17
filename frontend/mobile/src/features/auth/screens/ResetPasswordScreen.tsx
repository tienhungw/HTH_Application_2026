import { useEffect, useState } from 'react';
import { router, useLocalSearchParams } from 'expo-router';
import { StyleSheet, View } from 'react-native';
import { Controller, useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useTranslation } from 'react-i18next';
import { Button, Header, Input, Screen, Text, toast } from '@/components/ui';
import { fonts, fontSizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { isApiError } from '@/lib/errors';
import { FormError } from '../components/AuthParts';
import { applyServerErrors } from '../form';
import { useResetPassword } from '../hooks';
import { resetSchema, type ResetForm } from '../schemas';
import { AuthError } from '../types';

/**
 * A7 Đặt mật khẩu mới (A7-NewPassword.dc.html): POST /auth/password/reset {resetToken, newPassword,
 * confirmNewPassword}. Thành công → toast → đăng nhập. 2012 (resetToken hết hạn) → quay về A5.
 */
export function ResetPasswordScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const { resetToken } = useLocalSearchParams<{ resetToken?: string }>();
  const reset = useResetPassword();
  const [formError, setFormError] = useState<string | null>(null);
  const {
    control,
    handleSubmit,
    setError,
    formState: { isValid },
  } = useForm<ResetForm>({
    mode: 'onTouched',
    resolver: zodResolver(resetSchema),
    defaultValues: { newPassword: '', confirmNewPassword: '' },
  });

  useEffect(() => {
    if (!resetToken) {
      router.replace('/(auth)/forgot-password');
    }
  }, [resetToken]);

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null);
    try {
      await reset.mutateAsync({
        resetToken: resetToken ?? '',
        newPassword: values.newPassword,
        confirmNewPassword: values.confirmNewPassword,
      });
      toast.show(t('auth.reset.success'));
      router.replace('/(auth)/login');
    } catch (e) {
      if (isApiError(e) && e.code === AuthError.RESET_TOKEN_INVALID) {
        toast.error(t('auth.reset.expired'));
        router.replace('/(auth)/forgot-password');
        return;
      }
      setFormError(
        applyServerErrors(e, setError, ['newPassword', 'confirmNewPassword'], {
          [AuthError.PASSWORD_CONFIRMATION_MISMATCH]: 'confirmNewPassword',
        }),
      );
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
          title={t('auth.reset.submit')}
          size="lg"
          disabled={!isValid}
          loading={reset.isPending}
          onPress={onSubmit}
          testID="reset-submit"
        />
      }
    >
      <View style={styles.heading}>
        <Text variant="h1" accessibilityRole="header">
          {t('auth.reset.title')}
        </Text>
        <Text style={styles.subtitle}>{t('auth.reset.subtitle')}</Text>
      </View>
      <Controller
        control={control}
        name="newPassword"
        render={({ field, fieldState }) => (
          <Input
            floating
            required
            label={t('auth.reset.password')}
            password
            value={field.value}
            onChangeText={field.onChange}
            onBlur={field.onBlur}
            error={fieldState.error?.message}
            hint={t('auth.passwordRules.hint')}
            autoComplete="new-password"
            testID="reset-password"
          />
        )}
      />
      <Controller
        control={control}
        name="confirmNewPassword"
        render={({ field, fieldState }) => (
          <Input
            floating
            required
            label={t('auth.reset.confirmPassword')}
            password
            value={field.value}
            onChangeText={field.onChange}
            onBlur={field.onBlur}
            error={fieldState.error?.message}
            autoComplete="new-password"
            testID="reset-confirm"
          />
        )}
      />
      <FormError message={formError} />
      <View style={styles.flex} />
      <Text variant="caption" color={colors.muted}>
        {t('auth.reset.note')}
      </Text>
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
    flex: { flex: 1, minHeight: spacing.lg },
  });
}
