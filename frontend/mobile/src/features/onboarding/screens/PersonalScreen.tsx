import { useState } from 'react';
import { router } from 'expo-router';
import { launchImageLibraryAsync } from 'expo-image-picker';
import { Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Avatar, Button, DatePickerSheet, Input, Screen, Text, formatIsoDate } from '@/components/ui';
import { fontSizes, fonts, radius, sizes, spacing } from '@/constants/theme';
import { useMyProfile } from '@/features/profile';
import { useSession } from '@/stores/session';
import { todayInVietnam } from '@/utils/age';
import { formatPhone } from '@/utils/phone';
import { ONBOARDING_PATHS } from '../paths';
import { validatePersonal } from '../schemas';
import { useOnboardingStore } from '../store';
import { PERSONAL_LIMITS } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * B1 Thông tin cá nhân (B1-Personal.dc.html, Bước 1/4):
 * - ảnh đại diện tùy chọn (expo-image-picker, cắt vuông), chỉ giữ URI, upload sau khi onboarding xong;
 * - Họ tên / Email / SĐT chỉ đọc (GET /users/me, dự phòng account);
 * - Ngày sinh bắt buộc: Sheet 3 cột ngày / tháng / năm, tuổi 10–100 (@ValidDateOfBirth);
 * - Tiểu sử tùy chọn, đếm "x/500".
 */
const DEFAULT_DOB_AGE = 25;

export function PersonalScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const account = useSession((s) => s.account);
  const profile = useMyProfile();
  const personal = useOnboardingStore((s) => s.personal);
  const setPersonal = useOnboardingStore((s) => s.setPersonal);
  const serverErrors = useOnboardingStore((s) => s.serverErrors.personal);
  const clearServerErrors = useOnboardingStore((s) => s.clearServerErrors);
  const [pickingDate, setPickingDate] = useState(false);
  const [touched, setTouched] = useState<{ dateOfBirth?: boolean; bio?: boolean }>({});

  const today = todayInVietnam();
  const thisYear = Number(today.slice(0, 4));
  const errors = validatePersonal(personal, today);
  const shown = {
    dateOfBirth: serverErrors.dateOfBirth ?? (touched.dateOfBirth ? errors.dateOfBirth : undefined),
    bio: serverErrors.bio ?? (touched.bio ? errors.bio : undefined),
  };
  const valid = Object.keys(errors).length === 0 && Object.keys(serverErrors).length === 0;

  const displayName = profile.data?.displayName ?? '';
  const email = profile.data?.email ?? account?.email ?? '';
  const phone = profile.data?.phoneNumber ?? account?.phoneNumber ?? '';

  const pickAvatar = async () => {
    const result = await launchImageLibraryAsync({
      mediaTypes: ['images'],
      allowsEditing: true,
      aspect: [1, 1],
      quality: 0.8,
    });
    const asset = result.canceled ? undefined : result.assets[0];
    if (asset) {
      setPersonal({ avatar: { uri: asset.uri, mimeType: asset.mimeType, fileName: asset.fileName } });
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
          disabled={!valid}
          onPress={() => router.push(ONBOARDING_PATHS.health)}
          testID="personal-continue"
        />
      }
    >
      <Text variant="h1" accessibilityRole="header">
        {t('onboarding.personal.title')}
      </Text>

      <View style={styles.avatarRow}>
        <Avatar name={displayName || email} uri={personal.avatar?.uri} size={AVATAR_SIZE} testID="personal-avatar" />
        <Button
          title={personal.avatar ? t('onboarding.personal.changeAvatar') : t('onboarding.personal.addAvatar')}
          variant="secondary"
          onPress={() => void pickAvatar()}
          style={styles.avatarButton}
          testID="personal-avatar-pick"
        />
      </View>

      <View style={styles.readonly}>
        <ReadonlyRow label={t('onboarding.personal.name')} value={displayName} />
        <ReadonlyRow label={t('onboarding.personal.email')} value={email} />
        <ReadonlyRow label={t('onboarding.personal.phone')} value={formatPhone(phone)} last />
      </View>

      <View style={styles.field}>
        <Text variant="label">{t('onboarding.personal.dob')}</Text>
        <Pressable
          accessibilityRole="button"
          accessibilityLabel={t('onboarding.personal.dob')}
          accessibilityHint={t('onboarding.personal.dobPick')}
          onPress={() => setPickingDate(true)}
          style={[styles.dateBox, shown.dateOfBirth ? styles.dateBoxError : null]}
          testID="personal-dob"
        >
          <Text style={[styles.dateText, !personal.dateOfBirth && styles.placeholder]}>
            {personal.dateOfBirth ? formatIsoDate(personal.dateOfBirth) : t('onboarding.personal.dobPlaceholder')}
          </Text>
        </Pressable>
        {shown.dateOfBirth ? (
          <Text variant="caption" color={colors.dangerText} testID="personal-dob-error">
            {shown.dateOfBirth}
          </Text>
        ) : null}
      </View>

      <View style={styles.field}>
        <Input
          label={t('onboarding.personal.bio')}
          value={personal.bio}
          onChangeText={(bio) => {
            setPersonal({ bio });
            clearServerErrors('personal');
          }}
          onBlur={() => setTouched((s) => ({ ...s, bio: true }))}
          multiline
          maxLength={PERSONAL_LIMITS.bioMax}
          error={shown.bio}
          testID="personal-bio"
        />
        <Text variant="caption" style={styles.counter} testID="personal-bio-count">
          {t('onboarding.personal.bioCount', { count: personal.bio.length, max: PERSONAL_LIMITS.bioMax })}
        </Text>
      </View>

      <DatePickerSheet
        visible={pickingDate}
        value={personal.dateOfBirth}
        initial={`${thisYear - DEFAULT_DOB_AGE}-01-01`}
        minYear={thisYear - PERSONAL_LIMITS.maxAge - 1}
        maxYear={thisYear}
        title={t('onboarding.personal.dob')}
        onClose={() => {
          setPickingDate(false);
          setTouched((s) => ({ ...s, dateOfBirth: true }));
        }}
        onConfirm={(dateOfBirth) => {
          setPersonal({ dateOfBirth });
          clearServerErrors('personal');
          setPickingDate(false);
          setTouched((s) => ({ ...s, dateOfBirth: true }));
        }}
        testID="personal-dob-picker"
      />
    </Screen>
  );
}

const AVATAR_SIZE = 72; // B1

function ReadonlyRow({ label, value, last = false }: { label: string; value: string; last?: boolean }) {
  const styles = useStyles();
  const { colors } = useTheme();
  return (
    <View style={[styles.row, !last && styles.rowBorder]}>
      <Text variant="label" weight="regular" color={colors.muted}>
        {label}
      </Text>
      <Text variant="bodySm" weight="medium" style={styles.rowValue} numberOfLines={1}>
        {value}
      </Text>
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    content: { gap: spacing.lg + spacing.xxs, paddingTop: spacing.xxl },
    avatarRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.lg },
    avatarButton: { paddingHorizontal: spacing.lg },
    readonly: {
      backgroundColor: colors.surface,
      borderWidth: sizes.border,
      borderColor: colors.line,
      borderRadius: radius.input,
    },
    row: {
      flexDirection: 'row',
      justifyContent: 'space-between',
      alignItems: 'center',
      gap: spacing.md,
      paddingVertical: spacing.md + spacing.xxs,
      paddingHorizontal: spacing.lg,
    },
    rowBorder: { borderBottomWidth: sizes.border, borderBottomColor: colors.line },
    rowValue: { flexShrink: 1, textAlign: 'right' },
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
    dateBoxError: { borderColor: colors.danger, borderWidth: sizes.borderStrong },
    dateText: { fontFamily: fonts.regular, fontSize: fontSizes.lg, color: colors.ink },
    placeholder: { color: colors.offline },
    counter: { alignSelf: 'flex-end' },
  });
}
