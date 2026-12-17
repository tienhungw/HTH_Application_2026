import { StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Chip, Input, Text } from '@/components/ui';
import { spacing } from '@/constants/theme';
import { LIMITS, type ConditionSelection, type MedicalCondition } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * Tiền sử bệnh, chọn nhiều (B2-Health.dc.html, APP_SPEC B2):
 * - Danh sách lấy từ GET /users/medical-conditions (tên theo ngôn ngữ server trả), không ghi cứng.
 * - "Không có" loại trừ mọi lựa chọn khác; chọn một bệnh hoặc "Khác" thì tự bỏ "Không có".
 * - "Khác" mở ô ghi chú (otherConditionNote ≤ 255). Tối đa 10 mã.
 */
export function toggleNone(v: ConditionSelection): ConditionSelection {
  return v.none ? { ...v, none: false } : { none: true, codes: [], other: false, note: '' };
}

export function toggleCode(v: ConditionSelection, code: string, max: number = LIMITS.maxConditionCodes) {
  if (v.codes.includes(code)) {
    return { ...v, none: false, codes: v.codes.filter((c) => c !== code) };
  }
  if (v.codes.length >= max) {
    return v;
  }
  return { ...v, none: false, codes: [...v.codes, code] };
}

export function toggleOther(v: ConditionSelection): ConditionSelection {
  return v.other ? { ...v, other: false, note: '' } : { ...v, none: false, other: true };
}

export type MedicalConditionPickerProps = {
  conditions: MedicalCondition[];
  value: ConditionSelection;
  onChange: (value: ConditionSelection) => void;
  error?: string;
  loading?: boolean;
  loadError?: string | null;
  onRetry?: () => void;
  testID?: string;
};

export function MedicalConditionPicker({
  conditions,
  value,
  onChange,
  error,
  loading = false,
  loadError,
  onRetry,
  testID = 'conditions',
}: MedicalConditionPickerProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const full = value.codes.length >= LIMITS.maxConditionCodes;
  return (
    <View style={styles.wrap} accessibilityLabel={t('profile.health.conditions')}>
      <Text variant="label" style={styles.legend}>
        {t('profile.health.conditions')}
      </Text>
      {loading ? (
        <Text variant="caption" testID={`${testID}-loading`}>
          {t('common.loading')}
        </Text>
      ) : loadError ? (
        <View style={styles.loadError}>
          <Text variant="caption" color={colors.dangerText}>
            {loadError}
          </Text>
          {onRetry ? <Chip label={t('common.retry')} onPress={onRetry} testID={`${testID}-retry`} /> : null}
        </View>
      ) : (
        <View style={styles.chips}>
          <Chip
            label={t('profile.health.conditionNone')}
            selected={value.none}
            onPress={() => onChange(toggleNone(value))}
            testID={`${testID}-none`}
          />
          {conditions.map((c) => {
            const code = c.code ?? '';
            const selected = value.codes.includes(code);
            return (
              <Chip
                key={code}
                label={c.name ?? code}
                selected={selected}
                disabled={!selected && full}
                onPress={() => onChange(toggleCode(value, code))}
                testID={`${testID}-${code}`}
              />
            );
          })}
          <Chip
            label={value.other ? t('profile.health.conditionOther') : `+ ${t('profile.health.conditionOther')}`}
            selected={value.other}
            dashed
            onPress={() => onChange(toggleOther(value))}
            testID={`${testID}-other`}
          />
        </View>
      )}
      {value.other ? (
        <Input
          label={t('profile.health.otherNote')}
          value={value.note}
          onChangeText={(note) => onChange({ ...value, note })}
          maxLength={LIMITS.otherNoteMax}
          placeholder={t('profile.health.otherNotePlaceholder')}
          testID={`${testID}-other-note`}
        />
      ) : null}
      {error ? (
        <Text variant="caption" color={colors.dangerText} testID={`${testID}-error`}>
          {error}
        </Text>
      ) : null}
    </View>
  );
}

function useStyles() {
  return StyleSheet.create({
    wrap: { gap: spacing.sm },
    legend: { marginBottom: spacing.xxs },
    chips: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm - 1 },
    loadError: { gap: spacing.sm, alignItems: 'flex-start' },
  });
}
