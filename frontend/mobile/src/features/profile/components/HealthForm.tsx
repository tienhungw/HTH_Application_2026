import { StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Input } from '@/components/ui';
import { radius, sizes, spacing } from '@/constants/theme';
import type { HealthDraft, HealthErrors, HealthField, MedicalCondition } from '../types';
import { GenderPicker } from './GenderPicker';
import { MedicalConditionPicker } from './MedicalConditionPicker';
import { useTheme } from '@/hooks/useTheme';

/**
 * Form sức khỏe dùng chung B2 (onboarding) và H3 (giai đoạn 9), theo B2-Health.dc.html:
 * giới tính, chiều cao / cân nặng (2 cột, nhận dấu phẩy), tiền sử bệnh, thẻ ngưỡng cảnh báo nhịp tim (U13).
 * Form điều khiển: màn giữ value, kiểm tra bằng validateHealth và truyền errors (chỉ ô đã chạm).
 */
export type HealthFormProps = {
  value: HealthDraft;
  onChange: (value: HealthDraft) => void;
  errors?: HealthErrors;
  onBlurField?: (field: HealthField) => void;
  conditions: MedicalCondition[];
  conditionsLoading?: boolean;
  conditionsError?: string | null;
  onRetryConditions?: () => void;
  /** H3: giới tính chỉ đọc (quyết định D1). */
  genderLocked?: boolean;
  /** 220 − tuổi (tuổi lấy từ ngày sinh B1): hiện làm placeholder của ô ngưỡng nhịp tim. */
  estimatedHr?: number | null;
};

export function HealthForm({
  value,
  onChange,
  errors = {},
  onBlurField,
  conditions,
  conditionsLoading,
  conditionsError,
  onRetryConditions,
  genderLocked = false,
  estimatedHr,
}: HealthFormProps) {
  const styles = useStyles();
  const { t } = useTranslation();
  const set = <K extends keyof HealthDraft>(key: K, v: HealthDraft[K]) => onChange({ ...value, [key]: v });

  return (
    <View style={styles.form}>
      <GenderPicker
        value={value.gender}
        locked={genderLocked}
        onChange={(g) => {
          set('gender', g);
          onBlurField?.('gender');
        }}
        error={errors.gender}
      />
      <View style={styles.twoCols}>
        <View style={styles.col}>
          <Input
            label={t('profile.health.heightLabel')}
            value={value.heightCm}
            onChangeText={(v) => set('heightCm', v)}
            onBlur={() => onBlurField?.('heightCm')}
            keyboardType="decimal-pad"
            maxLength={5}
            error={errors.heightCm}
            testID="health-height"
          />
        </View>
        <View style={styles.col}>
          <Input
            label={t('profile.health.weightLabel')}
            value={value.weightKg}
            onChangeText={(v) => set('weightKg', v)}
            onBlur={() => onBlurField?.('weightKg')}
            keyboardType="decimal-pad"
            maxLength={5}
            error={errors.weightKg}
            testID="health-weight"
          />
        </View>
      </View>
      <MedicalConditionPicker
        conditions={conditions}
        value={value.conditions}
        onChange={(c) => {
          set('conditions', c);
          onBlurField?.('conditions');
        }}
        error={errors.conditions}
        loading={conditionsLoading}
        loadError={conditionsError}
        onRetry={onRetryConditions}
      />
      <View style={styles.hrCard}>
        <Input
          label={t('profile.health.hr')}
          value={value.hrThreshold}
          onChangeText={(v) => set('hrThreshold', v.replace(/\D/g, ''))}
          onBlur={() => onBlurField?.('hrThreshold')}
          keyboardType="number-pad"
          maxLength={3}
          unit={t('profile.health.bpm')}
          placeholder={t('profile.health.hrPlaceholder', { value: estimatedHr ?? 170 })}
          hint={t('profile.health.hrHint')}
          error={errors.hrThreshold}
          testID="health-hr"
        />
      </View>
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    form: { gap: spacing.lg },
    twoCols: { flexDirection: 'row', gap: spacing.md },
    col: { flex: 1 },
    hrCard: {
      padding: spacing.md,
      paddingHorizontal: spacing.md + spacing.xxs,
      borderRadius: radius.card,
      backgroundColor: colors.surface,
      borderWidth: sizes.border,
      borderColor: colors.line,
    },
  });
}
