import { Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Icon, Text } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { GENDERS, type Gender } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * Giới tính Nam / Nữ / Khác (B2-Health.dc.html): 3 nút cao 46, chọn → nền lam chữ trắng.
 * Quyết định D1: chỉ chọn một lần lúc onboarding → dòng cảnh báo dưới nút. locked (H3, giai đoạn 9): chỉ đọc, có
 * biểu tượng khóa, không bấm được.
 */
export type GenderPickerProps = {
  value: Gender | null;
  onChange?: (gender: Gender) => void;
  locked?: boolean;
  error?: string;
  testID?: string;
};

const GENDER_BUTTON_HEIGHT = 46; // B2

export function GenderPicker({ value, onChange, locked = false, error, testID = 'gender' }: GenderPickerProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  return (
    <View style={styles.wrap} accessibilityRole="radiogroup" accessibilityLabel={t('profile.health.gender')}>
      <View style={styles.labelRow}>
        <Text variant="label">{t('profile.health.gender')}</Text>
        {locked ? <Icon name="lock" size={sizes.iconSm - 4} color={colors.muted} /> : null}
      </View>
      <View style={styles.row}>
        {GENDERS.map((g) => {
          const selected = value === g;
          return (
            <Pressable
              key={g}
              accessibilityRole="radio"
              accessibilityState={{ selected, disabled: locked }}
              onPress={locked ? undefined : () => onChange?.(g)}
              testID={`${testID}-${g}`}
              style={[
                styles.button,
                selected ? styles.selected : styles.idle,
                locked && !selected && styles.lockedIdle,
              ]}
            >
              <Text style={[styles.text, selected && styles.textSelected]}>{t(`profile.genders.${g}`)}</Text>
            </Pressable>
          );
        })}
      </View>
      {error ? (
        <Text variant="caption" color={colors.dangerText} testID={`${testID}-error`}>
          {error}
        </Text>
      ) : null}
      <Text variant="caption" weight="medium" color={colors.warn}>
        {locked ? t('profile.health.genderLocked') : t('profile.health.genderOnce')}
      </Text>
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    wrap: { gap: spacing.xs + spacing.xxs },
    labelRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.xs, marginBottom: spacing.xxs },
    row: { flexDirection: 'row', gap: spacing.sm },
    button: {
      flex: 1,
      height: GENDER_BUTTON_HEIGHT,
      borderRadius: radius.input,
      alignItems: 'center',
      justifyContent: 'center',
    },
    idle: { backgroundColor: colors.surface, borderWidth: sizes.border, borderColor: colors.inputBorder },
    lockedIdle: { backgroundColor: colors.chip },
    selected: { backgroundColor: colors.primary },
    text: { fontFamily: fonts.regular, fontSize: fontSizes.md, color: colors.ink },
    textSelected: { fontFamily: fonts.semibold, color: colors.white },
  });
}
