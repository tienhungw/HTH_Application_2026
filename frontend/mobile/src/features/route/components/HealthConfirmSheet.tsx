import { useState } from 'react';
import { Pressable, ScrollView, StyleSheet, View, useWindowDimensions } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Button, DatePickerSheet, Sheet, Text, formatIsoDate } from '@/components/ui';
import { fontSizes, fonts, radius, sizes, spacing } from '@/constants/theme';
import {
  HealthForm,
  UserError,
  buildHealthRequest,
  hasErrors,
  healthDraftFromProfile,
  draftHasHeartCondition,
  useMedicalConditions,
  useUpdateHealth,
  useUpdateProfile,
  validateHealth,
  type HealthDraft,
  type HealthField,
  type MyProfile,
} from '@/features/profile';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { ageOn, estimatedAlertThreshold, todayInVietnam } from '@/utils/age';
import { useTheme } from '@/hooks/useTheme';

/**
 * E2 Xác nhận sức khỏe (Sheet trong luồng E1 / E3, không có route riêng). Chỉ hỏi phần còn thiếu:
 * - ngày sinh → PATCH /users/me/profile {dateOfBirth};
 * - cân nặng / chiều cao → PUT /users/me/health, gửi ĐẦY ĐỦ HealthProfileRequest, giữ nguyên giới tính cũ (D1: giới tính
 *   chỉ đọc, GenderPicker locked). 3017 GENDER_LOCKED không xảy ra nếu gửi đúng; gặp thì hiện message server.
 * Lưu xong (GET /users/me được làm mới trong hook) → onSaved() để màn gọi tiếp tục sang E3 / gửi lại gợi ý.
 */
export type HealthConfirmSheetProps = {
  visible: boolean;
  profile: MyProfile | undefined;
  needDob: boolean;
  needWeight: boolean;
  onClose: () => void;
  onSaved: () => void;
};

const MIN_AGE = 10;
const MAX_AGE = 100;

export function HealthConfirmSheet({
  visible,
  profile,
  needDob,
  needWeight,
  onClose,
  onSaved,
}: HealthConfirmSheetProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const { height } = useWindowDimensions();
  const conditions = useMedicalConditions();
  const updateProfile = useUpdateProfile();
  const updateHealth = useUpdateHealth();
  const [dob, setDob] = useState<string | null>(profile?.dateOfBirth ?? null);
  const [health, setHealth] = useState<HealthDraft>(() => healthDraftFromProfile(profile?.health));
  const [touched, setTouched] = useState<Partial<Record<HealthField, boolean>>>({});
  const [picking, setPicking] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const today = todayInVietnam();
  const thisYear = Number(today.slice(0, 4));
  const age = dob ? ageOn(dob, today) : null;
  const dobError =
    needDob && dob && (age === null || dob > today || age < MIN_AGE || age > MAX_AGE)
      ? t('onboarding.validation.dobAge', { min: MIN_AGE, max: MAX_AGE })
      : null;
  const healthErrors = needWeight ? validateHealth(health) : {};
  const shownHealth = Object.fromEntries(
    (Object.keys(healthErrors) as HealthField[]).filter((f) => touched[f]).map((f) => [f, healthErrors[f]]),
  );
  const valid = (!needDob || (!!dob && !dobError)) && !hasErrors(healthErrors);
  const saving = updateProfile.isPending || updateHealth.isPending;

  const save = async () => {
    setError(null);
    try {
      if (needDob && dob) {
        await updateProfile.mutateAsync({ dateOfBirth: dob });
      }
      if (needWeight) {
        // Giữ đúng giới tính cũ (D1): server khóa giới tính sau lần đầu
        const body = buildHealthRequest({ ...health, gender: profile?.health?.gender ?? health.gender });
        await updateHealth.mutateAsync(body);
      }
      onSaved();
    } catch (e) {
      if (isApiError(e) && e.code === UserError.GENDER_LOCKED) {
        setError(e.message);
      } else {
        setError(isApiError(e) ? (Object.values(e.fieldErrors)[0] ?? getErrorMessage(e)) : getErrorMessage(e));
      }
    }
  };

  return (
    <Sheet visible={visible} onClose={onClose} title={t('route.health.title')} testID="health-confirm">
      <ScrollView
        style={{ maxHeight: height * 0.65 }}
        contentContainerStyle={styles.content}
        keyboardShouldPersistTaps="handled"
      >
        <Text variant="bodySm" color={colors.ink2}>
          {t('route.health.description')}
        </Text>
        {needDob ? (
          <View style={styles.field}>
            <Text variant="label">{t('onboarding.personal.dob')}</Text>
            <Pressable
              accessibilityRole="button"
              accessibilityLabel={t('onboarding.personal.dob')}
              onPress={() => setPicking(true)}
              style={[styles.dateBox, dobError ? styles.dateError : null]}
              testID="health-confirm-dob"
            >
              <Text style={[styles.dateText, !dob && styles.placeholder]}>
                {dob ? formatIsoDate(dob) : t('onboarding.personal.dobPlaceholder')}
              </Text>
            </Pressable>
            {dobError ? (
              <Text variant="caption" color={colors.dangerText}>
                {dobError}
              </Text>
            ) : null}
          </View>
        ) : null}
        {needWeight ? (
          <HealthForm
            value={health}
            onChange={setHealth}
            errors={shownHealth}
            onBlurField={(f) => setTouched((s) => ({ ...s, [f]: true }))}
            conditions={conditions.data ?? []}
            conditionsLoading={conditions.isPending}
            conditionsError={conditions.isError ? getErrorMessage(conditions.error) : null}
            onRetryConditions={() => void conditions.refetch()}
            genderLocked={!!profile?.health?.gender}
            estimatedHr={estimatedAlertThreshold(age ?? profile?.age ?? null, draftHasHeartCondition(health))}
          />
        ) : null}
        {error ? (
          <Text variant="caption" color={colors.dangerText} testID="health-confirm-error">
            {error}
          </Text>
        ) : null}
      </ScrollView>
      <Button
        title={t('route.health.save')}
        size="lg"
        disabled={!valid}
        loading={saving}
        onPress={() => void save()}
        testID="health-confirm-save"
      />
      <DatePickerSheet
        visible={picking}
        value={dob}
        initial={`${thisYear - 25}-01-01`}
        minYear={thisYear - MAX_AGE - 1}
        maxYear={thisYear}
        title={t('onboarding.personal.dob')}
        onClose={() => setPicking(false)}
        onConfirm={(v) => {
          setDob(v);
          setPicking(false);
        }}
      />
    </Sheet>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    content: { gap: spacing.lg, paddingBottom: spacing.lg },
    field: { gap: spacing.xs + spacing.xxs },
    dateBox: {
      height: sizes.input,
      borderWidth: sizes.border,
      borderColor: colors.inputBorder,
      borderRadius: radius.input,
      backgroundColor: colors.surface,
      paddingHorizontal: spacing.md + spacing.xxs,
      justifyContent: 'center',
    },
    dateError: { borderColor: colors.danger, borderWidth: sizes.borderStrong },
    dateText: { fontFamily: fonts.regular, fontSize: fontSizes.lg, color: colors.ink },
    placeholder: { color: colors.offline },
  });
}
