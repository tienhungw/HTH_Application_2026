import { useState } from 'react';
import { StyleSheet } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Button, Input, Screen, Text } from '@/components/ui';
import { spacing } from '@/constants/theme';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { NoSocialProviderError, SocialCancelledError, useChangePhone } from '../hooks';
import { phoneSchema } from '../schemas';
import { useTheme } from '@/hooks/useTheme';
import { digitsOnly, PHONE_INPUT_MAX_LENGTH } from '@/utils/phone';

/**
 * B0 Số điện thoại (chỉ khi account.phoneNumber = null: tài khoản tạo từ Google / Facebook). PUT /auth/phone với token
 * mạng xã hội MỚI lấy ngay lúc bấm. 2002 (SĐT đã được dùng) → lỗi dưới ô. Thành công → _layout chuyển sang B1.
 */
const PHONE_ALREADY_EXISTS = 2002;

export function PhoneScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const changePhone = useChangePhone();
  const [phone, setPhone] = useState('');
  const [touched, setTouched] = useState(false);
  const [fieldError, setFieldError] = useState<string | null>(null);
  const [formError, setFormError] = useState<string | null>(null);

  const parsed = phoneSchema.safeParse(phone);
  const localError = touched && !parsed.success ? (parsed.error.issues[0]?.message ?? null) : null;

  const submit = async () => {
    setFieldError(null);
    setFormError(null);
    try {
      await changePhone.mutateAsync(phone);
    } catch (e) {
      if (e instanceof SocialCancelledError) {
        return;
      }
      if (e instanceof NoSocialProviderError) {
        setFormError(t('onboarding.phone.noProvider'));
      } else if (isApiError(e) && (e.code === PHONE_ALREADY_EXISTS || e.fieldErrors.newPhoneNumber)) {
        setFieldError(e.fieldErrors.newPhoneNumber ?? e.message);
      } else {
        setFormError(getErrorMessage(e));
      }
    }
  };

  return (
    <Screen
      scroll
      edges={['bottom']}
      contentStyle={styles.content}
      footer={
        <Button
          title={t('onboarding.continue')}
          size="lg"
          disabled={!parsed.success}
          loading={changePhone.isPending}
          onPress={() => void submit()}
          testID="phone-submit"
        />
      }
    >
      <Text variant="h1" accessibilityRole="header">
        {t('onboarding.phone.title')}
      </Text>
      <Text variant="bodySm" color={colors.ink2}>
        {t('onboarding.phone.description')}
      </Text>
      <Input
        label={t('onboarding.phone.label')}
        value={phone}
        onChangeText={(v) => {
          setPhone(digitsOnly(v));
          setFieldError(null);
        }}
        onBlur={() => setTouched(true)}
        keyboardType="number-pad"
        maxLength={PHONE_INPUT_MAX_LENGTH}
        autoComplete="tel"
        placeholder={t('onboarding.phone.placeholder')}
        error={fieldError ?? localError ?? undefined}
        testID="phone-input"
      />
      {formError ? (
        <Text variant="caption" color={colors.dangerText} testID="phone-form-error">
          {formError}
        </Text>
      ) : null}
    </Screen>
  );
}

function useStyles() {
  return StyleSheet.create({
    content: { gap: spacing.lg, paddingTop: spacing.xxl },
  });
}
