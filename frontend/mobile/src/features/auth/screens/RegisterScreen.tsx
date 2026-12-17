import { useState } from 'react';
import { router } from 'expo-router';
import { StyleSheet, View } from 'react-native';
import { Controller, useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useTranslation } from 'react-i18next';
import { Button, Header, Input, Screen, Text } from '@/components/ui';
import { fonts, fontSizes, spacing } from '@/constants/theme';
import { Checkbox, FormError } from '../components/AuthParts';
import { applyServerErrors } from '../form';
import { useRegister } from '../hooks';
import { registerSchema, type RegisterForm } from '../schemas';
import { AuthError } from '../types';
import { useTheme } from '@/hooks/useTheme';
import { digitsOnly, PHONE_INPUT_MAX_LENGTH } from '@/utils/phone';

/**
 * A3 Đăng ký: email, mật khẩu, nhập lại, họ tên (có dấu), số điện thoại (chỉ nhận chữ số) — đúng RegisterRequest, không
 * có ngày sinh / giới tính (nhập ở B1). Phải tích đồng ý điều khoản mới bấm được "Đăng ký". → POST
 * /auth/register → A4 (purpose REGISTER). Lỗi 2001 → ô email, 2002 → ô SĐT, 2013 → ô nhập lại, 1001 → theo fieldErrors.
 * Lỗi từng ô chỉ hiện sau khi rời ô (mode onTouched); yêu cầu mật khẩu là một dòng xám, sai thì cùng câu đó chuyển đỏ.
 */
const FIELDS = ['email', 'phoneNumber', 'displayName', 'password', 'confirmPassword'] as const;

export function RegisterScreen() {
  const styles = useStyles();
  const { t } = useTranslation();
  const register = useRegister();
  const [formError, setFormError] = useState<string | null>(null);
  const [acceptedTerms, setAcceptedTerms] = useState(false);
  const {
    control,
    handleSubmit,
    setError,
    formState: { isValid },
  } = useForm<RegisterForm>({
    mode: 'onTouched',
    resolver: zodResolver(registerSchema),
    defaultValues: { email: '', phoneNumber: '', displayName: '', password: '', confirmPassword: '' },
  });

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null);
    try {
      const res = await register.mutateAsync({
        email: values.email.trim(),
        phoneNumber: values.phoneNumber.trim(),
        displayName: values.displayName.trim(),
        password: values.password,
        confirmPassword: values.confirmPassword,
      });
      router.push({
        pathname: '/(auth)/verify-otp',
        params: {
          purpose: 'REGISTER',
          identifier: res.email ?? values.email.trim(),
          maskedEmail: res.otp?.maskedEmail ?? '',
          resendIn: String(res.otp?.resendAvailableInSeconds ?? 0),
          expiresIn: String(res.otp?.otpExpiresInSeconds ?? 0),
        },
      });
    } catch (e) {
      setFormError(
        applyServerErrors(e, setError, FIELDS, {
          [AuthError.EMAIL_ALREADY_EXISTS]: 'email',
          [AuthError.PHONE_ALREADY_EXISTS]: 'phoneNumber',
          [AuthError.PASSWORD_CONFIRMATION_MISMATCH]: 'confirmPassword',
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
          title={t('auth.register.submit')}
          size="lg"
          disabled={!isValid || !acceptedTerms}
          loading={register.isPending}
          onPress={onSubmit}
          testID="register-submit"
        />
      }
    >
      <View style={styles.heading}>
        <Text variant="h1" accessibilityRole="header">
          {t('auth.register.title')}
        </Text>
        <Text style={styles.subtitle}>{t('auth.register.subtitle')}</Text>
      </View>
      <Controller
        control={control}
        name="email"
        render={({ field, fieldState }) => (
          <Input
            floating
            required
            label={t('auth.register.email')}
            value={field.value}
            onChangeText={field.onChange}
            onBlur={field.onBlur}
            error={fieldState.error?.message}
            keyboardType="email-address"
            autoCapitalize="none"
            autoComplete="email"
            testID="register-email"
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
            label={t('auth.register.password')}
            value={field.value}
            onChangeText={field.onChange}
            onBlur={field.onBlur}
            error={fieldState.error?.message}
            password
            hint={t('auth.passwordRules.hint')}
            autoComplete="new-password"
            testID="register-password"
          />
        )}
      />
      <Controller
        control={control}
        name="confirmPassword"
        render={({ field, fieldState }) => (
          <Input
            floating
            required
            label={t('auth.register.confirmPassword')}
            value={field.value}
            onChangeText={field.onChange}
            onBlur={field.onBlur}
            error={fieldState.error?.message}
            password
            autoComplete="new-password"
            testID="register-confirm"
          />
        )}
      />
      <Controller
        control={control}
        name="displayName"
        render={({ field, fieldState }) => (
          <Input
            floating
            required
            label={t('auth.register.displayName')}
            // Không truyền value: ô có điều khiển bị gán lại giá trị mỗi lần gõ làm bộ gõ tiếng Việt (Telex/VNI) mất
            // trạng thái ghép dấu trên Android. Form vẫn nhận giá trị qua onChangeText.
            defaultValue={field.value}
            onChangeText={field.onChange}
            onBlur={field.onBlur}
            error={fieldState.error?.message}
            autoCapitalize="words"
            testID="register-name"
          />
        )}
      />
      <Controller
        control={control}
        name="phoneNumber"
        render={({ field, fieldState }) => (
          <Input
            floating
            required
            label={t('auth.register.phone')}
            value={field.value}
            onChangeText={(v) => field.onChange(digitsOnly(v))}
            onBlur={field.onBlur}
            error={fieldState.error?.message}
            keyboardType="number-pad"
            maxLength={PHONE_INPUT_MAX_LENGTH}
            autoComplete="tel"
            testID="register-phone"
          />
        )}
      />
      <Checkbox checked={acceptedTerms} onChange={setAcceptedTerms} testID="register-terms">
        <Text style={styles.terms}>
          {t('auth.register.termsPrefix')}
          <Text style={[styles.terms, styles.link]}>{t('auth.register.terms')}</Text>
          {t('auth.register.and')}
          <Text style={[styles.terms, styles.link]}>{t('auth.register.privacy')}</Text>
          {t('auth.register.termsSuffix')}
        </Text>
      </Checkbox>
      <FormError message={formError} />
    </Screen>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    content: { gap: spacing.lg, paddingBottom: spacing.xxl },
    heading: { gap: spacing.sm, marginTop: spacing.sm, marginBottom: spacing.sm },
    subtitle: {
      fontFamily: fonts.regular,
      fontSize: fontSizes.lg,
      lineHeight: fontSizes.lg * 1.4,
      color: colors.muted,
    },
    terms: { fontFamily: fonts.regular, fontSize: fontSizes.md, lineHeight: fontSizes.md * 1.5, color: colors.ink2 },
    link: { color: colors.primary, textDecorationLine: 'underline' },
  });
}
