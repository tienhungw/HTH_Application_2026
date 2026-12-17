import { useState } from 'react';
import { router } from 'expo-router';
import { StyleSheet } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Button, Screen, Text } from '@/components/ui';
import { spacing } from '@/constants/theme';
import {
  HealthForm,
  draftHasHeartCondition,
  hasErrors,
  useMedicalConditions,
  validateHealth,
  type HealthField,
} from '@/features/profile';
import { getErrorMessage } from '@/lib/errors';
import { ageOn, estimatedAlertThreshold, todayInVietnam } from '@/utils/age';
import { ONBOARDING_PATHS } from '../paths';
import { useOnboardingStore } from '../store';

/**
 * B2 Sức khỏe (B2-Health.dc.html, Bước 2/4): HealthForm dùng chung. Danh mục bệnh từ GET /users/medical-conditions.
 * Ngưỡng nhịp tim (U13) tùy chọn: placeholder là 220 − tuổi (từ ngày sinh B1); không gửi lên server cùng onboarding.
 * Lỗi 3004 / 3005 / 1001 health.* từ B3 được gắn vào đây (store.serverErrors.health).
 */
export function HealthScreen() {
  const { t } = useTranslation();
  const health = useOnboardingStore((s) => s.health);
  const setHealth = useOnboardingStore((s) => s.setHealth);
  const dateOfBirth = useOnboardingStore((s) => s.personal.dateOfBirth);
  const serverErrors = useOnboardingStore((s) => s.serverErrors.health);
  const clearServerErrors = useOnboardingStore((s) => s.clearServerErrors);
  const conditions = useMedicalConditions();
  const [touched, setTouched] = useState<Partial<Record<HealthField, boolean>>>({});

  const errors = validateHealth(health);
  const shown = Object.fromEntries(
    (Object.keys(errors) as HealthField[]).filter((f) => touched[f]).map((f) => [f, errors[f]]),
  );
  const valid = !hasErrors(errors) && !hasErrors(serverErrors) && conditions.isSuccess;
  const estimated = estimatedAlertThreshold(
    dateOfBirth ? ageOn(dateOfBirth, todayInVietnam()) : null,
    draftHasHeartCondition(health),
  );

  return (
    <Screen
      scroll
      edges={['bottom']}
      contentStyle={styles.content}
      footer={
        <Button
          title={t('onboarding.continue')}
          size="lg"
          disabled={!valid}
          onPress={() => router.push(ONBOARDING_PATHS.contacts)}
          testID="health-continue"
        />
      }
    >
      <Text variant="h1" accessibilityRole="header">
        {t('onboarding.health.title')}
      </Text>
      <HealthForm
        value={health}
        onChange={(next) => {
          setHealth(next);
          if (hasErrors(serverErrors)) {
            clearServerErrors('health');
          }
        }}
        errors={{ ...shown, ...serverErrors }}
        onBlurField={(field) => setTouched((s) => ({ ...s, [field]: true }))}
        conditions={conditions.data ?? []}
        conditionsLoading={conditions.isPending}
        conditionsError={conditions.isError ? getErrorMessage(conditions.error) : null}
        onRetryConditions={() => void conditions.refetch()}
        estimatedHr={estimated}
      />
    </Screen>
  );
}

const styles = StyleSheet.create({
  content: { gap: spacing.lg, paddingTop: spacing.lg },
});
