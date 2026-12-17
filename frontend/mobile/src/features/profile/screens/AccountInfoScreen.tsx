import { useState, type ReactNode } from 'react';
import { ActivityIndicator, Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { router, usePreventRemove } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { useQueryClient } from '@tanstack/react-query';
import { SafeAreaView } from 'react-native-safe-area-context';
import { Avatar, DatePickerSheet, Dialog, ErrorState, Icon, Input, Text, toast } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { useSession } from '@/stores/session';
import { vnDayMonthYear } from '@/utils/vnTime';
import { AvatarActionsSheet } from '../components/AvatarActionsSheet';
import { ChangePasswordSheet } from '../components/ChangePasswordSheet';
import { ChangePhoneSheet } from '../components/AccountSheets';
import { HealthForm } from '../components/HealthForm';
import { buildProfilePatch } from '../components/PersonalInfoSheet';
import { profileKeys, useMedicalConditions, useMyProfile, useUpdateHealth, useUpdateProfile } from '../hooks';
import {
  buildHealthRequest,
  draftHasHeartCondition,
  healthDraftFromProfile,
  hasErrors,
  validateHealth,
} from '../schemas';
import { estimatedAlertThreshold } from '@/utils/age';
import type { HealthDraft, HealthField, MyProfile } from '../types';
import { EmergencyContactsSection } from './ContactsScreen';

/**
 * Thông tin tài khoản (mở từ "Chỉnh sửa" ở trang cá nhân và từ Cài đặt): xem và sửa trong một màn.
 * - Thông tin cá nhân: email (chỉ đọc), họ tên, ngày sinh, tiểu sử, số điện thoại (đổi qua OTP) → PATCH /users/me/profile.
 * - Sức khỏe: giới tính (chỉ đọc), chiều cao, cân nặng, ngưỡng nhịp tim (gợi ý 220 − tuổi), bệnh nền → PUT /users/me/health.
 * - Liên hệ khẩn cấp: tên, số điện thoại, mối quan hệ; mỗi thao tác lưu ngay.
 * Nút "Lưu" trên thanh tiêu đề lưu phần cá nhân + sức khỏe; rời màn khi còn thay đổi chưa lưu thì hỏi lại.
 */
const BIO_MAX = 500;

export function AccountInfoScreen() {
  const { t } = useTranslation();
  const profile = useMyProfile();
  const styles = useStyles();
  const { colors } = useTheme();
  if (profile.isError) {
    return (
      <SafeAreaView style={styles.safe} edges={['top']}>
        <Header title={t('profile.edit.title')} />
        <ErrorState
          title={t('common.loadError')}
          message={getErrorMessage(profile.error)}
          actionLabel={t('common.retry')}
          onAction={() => void profile.refetch()}
        />
      </SafeAreaView>
    );
  }
  if (!profile.data) {
    return (
      <SafeAreaView style={styles.safe} edges={['top']}>
        <Header title={t('profile.edit.title')} />
        <ActivityIndicator color={colors.primary} style={styles.loading} />
      </SafeAreaView>
    );
  }
  return <AccountEditor key={profile.data.userId} profile={profile.data} />;
}

type PersonalDraft = { displayName: string; dateOfBirth: string; bio: string };

function AccountEditor({ profile }: { profile: MyProfile }) {
  const { t } = useTranslation();
  const styles = useStyles();
  const { colors } = useTheme();
  const client = useQueryClient();
  const account = useSession((s) => s.account);
  const setAccount = useSession((s) => s.setAccount);
  const updateProfile = useUpdateProfile();
  const updateHealth = useUpdateHealth();
  const conditions = useMedicalConditions();

  const [personalInitial, setPersonalInitial] = useState<PersonalDraft>(() => ({
    displayName: profile.displayName ?? '',
    dateOfBirth: profile.dateOfBirth ?? '',
    bio: profile.bio ?? '',
  }));
  const [personal, setPersonal] = useState(personalInitial);
  const [healthInitial, setHealthInitial] = useState(() => healthDraftFromProfile(profile.health));
  const [health, setHealth] = useState<HealthDraft>(healthInitial);
  const [touched, setTouched] = useState<Partial<Record<HealthField, boolean>>>({});
  const [dateOpen, setDateOpen] = useState(false);
  const [avatarOpen, setAvatarOpen] = useState(false);
  const [phoneOpen, setPhoneOpen] = useState(false);
  const [passwordOpen, setPasswordOpen] = useState(false);
  const [leaveAction, setLeaveAction] = useState<(() => void) | null>(null);
  const [discarding, setDiscarding] = useState(false);
  const [saving, setSaving] = useState(false);
  const [thisYear] = useState(() => new Date().getFullYear());

  const patch = buildProfilePatch(personalInitial, personal);
  const personalDirty = Object.keys(patch).length > 0;
  const healthDirty = JSON.stringify(health) !== JSON.stringify(healthInitial);
  const dirty = personalDirty || healthDirty;

  const name = personal.displayName.trim();
  const age = personal.dateOfBirth ? thisYear - Number(personal.dateOfBirth.slice(0, 4)) : 0;
  const nameError = name.length < 2 || name.length > 100 ? t('profile.edit.nameInvalid') : undefined;
  const dobError = !personal.dateOfBirth || age < 10 || age > 100 ? t('profile.edit.dobInvalid') : undefined;
  const healthValidation = validateHealth(health);
  const healthErrors = Object.fromEntries(
    (Object.keys(healthValidation) as HealthField[])
      .filter((field) => touched[field])
      .map((field) => [field, healthValidation[field]]),
  );
  const invalid = Boolean(nameError || dobError) || hasErrors(healthValidation);
  // Ngưỡng hệ thống dùng khi để trống ô: cùng công thức running-service (theo tuổi, bệnh tim)
  const estimatedHr = estimatedAlertThreshold(age > 0 ? age : null, draftHasHeartCondition(health));

  usePreventRemove(dirty && !discarding, ({ repeat }) => setLeaveAction(() => repeat));

  const save = async () => {
    if (!dirty || invalid) {
      return;
    }
    setSaving(true);
    try {
      if (personalDirty) {
        const saved = await updateProfile.mutateAsync(patch);
        setPersonalInitial(personal);
        if (account) {
          setAccount({
            ...account,
            displayName: saved.displayName ?? personal.displayName,
            dateOfBirth: saved.dateOfBirth ?? personal.dateOfBirth,
            bio: saved.bio ?? personal.bio,
          });
        }
      }
      if (healthDirty) {
        await updateHealth.mutateAsync(buildHealthRequest(health));
        setHealthInitial(health);
      }
      toast.show(t('profile.edit.saved'));
    } catch (error) {
      if (isApiError(error) && error.code === 3017) {
        await client.invalidateQueries({ queryKey: profileKeys.me });
        toast.error(getErrorMessage(error));
      } else if (isApiError(error) && (error.code === 3004 || error.code === 3005)) {
        setTouched((state) => ({ ...state, conditions: true }));
      } else if (isApiError(error) && error.code === 3016) {
        toast.show(t('profile.info.noChanges'));
      } else {
        toast.error(getErrorMessage(error));
      }
    } finally {
      setSaving(false);
    }
  };

  return (
    <SafeAreaView style={styles.safe} edges={['top']}>
      <Header
        title={t('profile.edit.title')}
        right={
          <Pressable
            accessibilityRole="button"
            accessibilityState={{ disabled: !dirty || invalid || saving }}
            disabled={!dirty || invalid || saving}
            onPress={() => void save()}
            hitSlop={spacing.sm}
            style={styles.saveBtn}
            testID="account-save"
          >
            {saving ? (
              <ActivityIndicator color={colors.primary} />
            ) : (
              <Text style={[styles.saveText, (!dirty || invalid) && styles.saveTextOff]}>{t('common.save')}</Text>
            )}
          </Pressable>
        }
      />
      <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
        <Pressable
          accessibilityRole="button"
          accessibilityLabel={t('profile.avatar.open')}
          onPress={() => setAvatarOpen(true)}
          style={styles.avatarWrap}
          testID="account-avatar"
        >
          <Avatar uri={profile.avatarUrl} name={personal.displayName} size={96} />
          <View style={styles.avatarBadge}>
            <Icon name="camera" size={sizes.iconSm} color={colors.ink} />
          </View>
        </Pressable>

        <Section title={t('profile.edit.personal')}>
          <Input floating required label={t('profile.info.email')} value={profile.email ?? ''} editable={false} />
          <Input
            floating
            required
            label={t('profile.info.name')}
            // Không truyền value: bộ gõ tiếng Việt trên Android mất trạng thái ghép dấu khi ô bị gán lại giá trị
            defaultValue={personal.displayName}
            onChangeText={(displayName) => setPersonal((d) => ({ ...d, displayName }))}
            error={nameError}
            maxLength={100}
            autoCapitalize="words"
            testID="account-name"
          />
          <FieldBox
            label={t('profile.info.dateOfBirth')}
            required
            value={personal.dateOfBirth ? vnDayMonthYear(`${personal.dateOfBirth}T12:00:00+07:00`) : ''}
            icon="calendar"
            error={dobError}
            onPress={() => setDateOpen(true)}
            testID="account-dob"
          />
          <View>
            <Input
              floating
              label={t('profile.info.bio')}
              defaultValue={personal.bio}
              onChangeText={(bio) => setPersonal((d) => ({ ...d, bio }))}
              multiline
              maxLength={BIO_MAX}
              testID="account-bio"
            />
            <Text style={styles.counter}>{`${personal.bio.length}/${BIO_MAX}`}</Text>
          </View>
          <FieldBox
            label={t('profile.info.phone')}
            value={profile.phoneNumber ?? ''}
            icon="edit"
            hint={t('profile.edit.phoneHint')}
            onPress={() => setPhoneOpen(true)}
            testID="account-phone"
          />
        </Section>

        <Section title={t('profile.edit.health')}>
          <HealthForm
            value={health}
            onChange={setHealth}
            errors={healthErrors}
            onBlurField={(field) => setTouched((state) => ({ ...state, [field]: true }))}
            conditions={conditions.data ?? []}
            conditionsLoading={conditions.isPending}
            conditionsError={conditions.isError ? getErrorMessage(conditions.error) : null}
            onRetryConditions={() => void conditions.refetch()}
            genderLocked
            estimatedHr={estimatedHr}
          />
          {!health.hrThreshold.trim() ? (
            <View style={styles.hrNote} testID="account-estimated-hr">
              <Icon name="heart" size={sizes.iconSm} color={colors.danger} />
              <Text style={styles.hrText}>{t('profile.edit.estimatedHr', { value: estimatedHr })}</Text>
            </View>
          ) : null}
        </Section>

        <Section title={t('profile.edit.contacts')} subtitle={t('profile.edit.contactsHint')}>
          <EmergencyContactsSection />
        </Section>
      </ScrollView>

      <DatePickerSheet
        visible={dateOpen}
        value={personal.dateOfBirth || null}
        initial={personal.dateOfBirth || '2000-01-01'}
        minYear={thisYear - 100}
        maxYear={thisYear - 10}
        title={t('profile.info.dateOfBirth')}
        onClose={() => setDateOpen(false)}
        onConfirm={(dateOfBirth) => {
          setPersonal((d) => ({ ...d, dateOfBirth }));
          setDateOpen(false);
        }}
      />
      {avatarOpen ? (
        <AvatarActionsSheet visible hasAvatar={Boolean(profile.avatarUrl)} onClose={() => setAvatarOpen(false)} />
      ) : null}
      {phoneOpen ? (
        <ChangePhoneSheet
          visible
          onClose={() => setPhoneOpen(false)}
          onUpdated={() => void client.invalidateQueries({ queryKey: profileKeys.me })}
          onSetPassword={() => {
            setPhoneOpen(false);
            setPasswordOpen(true);
          }}
        />
      ) : null}
      {passwordOpen ? <ChangePasswordSheet visible onClose={() => setPasswordOpen(false)} /> : null}
      <Dialog
        visible={leaveAction !== null}
        title={t('profile.health.leaveTitle')}
        message={t('profile.health.leaveMessage')}
        confirmLabel={t('profile.health.discard')}
        cancelLabel={t('common.cancel')}
        onCancel={() => setLeaveAction(null)}
        onConfirm={() => {
          const action = leaveAction;
          setDiscarding(true);
          setLeaveAction(null);
          requestAnimationFrame(() => action?.());
        }}
      />
    </SafeAreaView>
  );
}

function Header({ title, right }: { title: string; right?: ReactNode }) {
  const styles = useStyles();
  const { t } = useTranslation();
  return (
    <View style={styles.header}>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={t('common.back')}
        onPress={() => router.back()}
        style={styles.headerBtn}
        testID="account-back"
      >
        <Icon name="back" />
      </Pressable>
      <Text style={styles.headerTitle} numberOfLines={1} accessibilityRole="header">
        {title}
      </Text>
      <View style={styles.headerBtn}>{right}</View>
    </View>
  );
}

function Section({ title, subtitle, children }: { title: string; subtitle?: string; children: ReactNode }) {
  const styles = useStyles();
  return (
    <View style={styles.section}>
      <Text style={styles.sectionTitle}>{title}</Text>
      {subtitle ? <Text style={styles.sectionSub}>{subtitle}</Text> : null}
      <View style={styles.card}>{children}</View>
    </View>
  );
}

/** Ô chỉ bấm (ngày sinh, số điện thoại) cùng dáng với ô nhập nhãn nổi. */
function FieldBox({
  label,
  value,
  icon,
  required = false,
  error,
  hint,
  onPress,
  testID,
}: {
  label: string;
  value: string;
  icon: 'calendar' | 'edit';
  required?: boolean;
  error?: string;
  hint?: string;
  onPress: () => void;
  testID?: string;
}) {
  const styles = useStyles();
  const { colors } = useTheme();
  return (
    <View style={styles.fieldWrap}>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={label}
        onPress={onPress}
        style={[styles.field, error ? styles.fieldError : null]}
        testID={testID}
      >
        <View style={styles.flex}>
          <Text style={styles.fieldLabel}>
            {label}
            {required ? <Text style={styles.required}>*</Text> : null}
          </Text>
          <Text style={[styles.fieldValue, !value && styles.fieldPlaceholder]} numberOfLines={1}>
            {value || '—'}
          </Text>
        </View>
        <Icon name={icon} size={sizes.icon} color={colors.muted} />
      </Pressable>
      {error ? <Text style={styles.errorText}>{error}</Text> : hint ? <Text style={styles.hint}>{hint}</Text> : null}
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    safe: { flex: 1, backgroundColor: colors.chip },
    flex: { flex: 1 },
    loading: { marginTop: spacing.xxxl },
    header: {
      flexDirection: 'row',
      alignItems: 'center',
      height: sizes.header,
      paddingHorizontal: spacing.sm,
      backgroundColor: colors.paper,
      borderBottomWidth: sizes.border,
      borderBottomColor: colors.line,
    },
    headerBtn: {
      minWidth: sizes.touch + spacing.lg,
      height: sizes.touch,
      alignItems: 'center',
      justifyContent: 'center',
    },
    headerTitle: { flex: 1, textAlign: 'center', fontFamily: fonts.bold, fontSize: fontSizes.xl, color: colors.ink },
    saveBtn: { paddingHorizontal: spacing.sm, minHeight: sizes.touch, justifyContent: 'center' },
    saveText: { fontFamily: fonts.semibold, fontSize: fontSizes.lg, color: colors.primary },
    saveTextOff: { color: colors.disabledText },
    content: { padding: spacing.screen, paddingBottom: spacing.xxxl, gap: spacing.xl },
    avatarWrap: { alignSelf: 'center' },
    avatarBadge: {
      position: 'absolute',
      right: -spacing.xs,
      bottom: -spacing.xs,
      width: sizes.touch - spacing.xs,
      height: sizes.touch - spacing.xs,
      borderRadius: radius.pill,
      backgroundColor: colors.surface,
      borderWidth: sizes.border,
      borderColor: colors.line,
      alignItems: 'center',
      justifyContent: 'center',
    },
    section: { gap: spacing.sm },
    sectionTitle: { fontFamily: fonts.bold, fontSize: fontSizes.xl, color: colors.ink },
    sectionSub: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted, marginTop: -spacing.xs },
    card: {
      gap: spacing.md,
      padding: spacing.lg,
      borderRadius: radius.cardLg,
      backgroundColor: colors.surface,
    },
    counter: {
      alignSelf: 'flex-end',
      marginTop: spacing.xs,
      fontFamily: fonts.regular,
      fontSize: fontSizes.sm,
      color: colors.muted,
    },
    fieldWrap: { gap: spacing.xs },
    field: {
      flexDirection: 'row',
      alignItems: 'center',
      minHeight: sizes.input + spacing.md,
      paddingHorizontal: spacing.xl,
      paddingVertical: spacing.sm,
      borderRadius: radius.input,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
    },
    fieldError: { borderColor: colors.danger, borderWidth: sizes.borderStrong },
    fieldLabel: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    required: { color: colors.danger },
    fieldValue: { marginTop: spacing.xxs, fontFamily: fonts.regular, fontSize: fontSizes.lg, color: colors.ink },
    fieldPlaceholder: { color: colors.muted },
    errorText: { fontFamily: fonts.regular, fontSize: fontSizes.xs, color: colors.dangerText },
    hint: { fontFamily: fonts.regular, fontSize: fontSizes.xs, color: colors.muted },
    hrNote: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      padding: spacing.md,
      borderRadius: radius.input,
      backgroundColor: colors.dangerSoft,
    },
    hrText: { flex: 1, fontFamily: fonts.medium, fontSize: fontSizes.sm, color: colors.dangerText },
  });
}
