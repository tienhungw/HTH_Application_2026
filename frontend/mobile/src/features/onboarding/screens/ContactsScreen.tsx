import { useState } from 'react';
import { router } from 'expo-router';
import { StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Button, Screen, Text, toast } from '@/components/ui';
import { radius, sizes, spacing } from '@/constants/theme';
import {
  EmergencyContactsForm,
  UserError,
  findPhoneConflictRows,
  hasErrors,
  validateContacts,
  type ContactErrors,
  type ContactField,
} from '@/features/profile';
import { ErrorCode, getErrorMessage, isApiError } from '@/lib/errors';
import { useSession } from '@/stores/session';
import { mapOnboardingFieldErrors } from '../build';
import { useSubmitOnboarding } from '../hooks';
import { HOME_PATH, ONBOARDING_PATHS } from '../paths';
import { useOnboardingStore } from '../store';
import { useTheme } from '@/hooks/useTheme';

/**
 * B3 Người liên hệ khẩn cấp (B3-Contacts.dc.html, Bước 3/4). "Tiếp tục" gửi POST /users/me/onboarding (một lần).
 * Lỗi server:
 * - 3008 trùng số / 3012 trùng số của mình → đánh dấu đúng dòng (server không nói dòng nào: app tự so số đã chuẩn hóa);
 * - 1001 → theo tên trường; trường của B1 / B2 thì quay về bước đó;
 * - 3004 / 3005 (bệnh lý) → quay về B2, báo dưới mục tiền sử bệnh;
 * - 3002 đã hoàn tất → cập nhật session, vào thẳng Trang chủ;
 * - 3003 → _layout tự quay về B1 (không báo lỗi đỏ);
 * - mất mạng / 5xx → giữ nguyên dữ liệu, thông báo + nút Thử lại.
 */
type Failure = { message: string; retry: boolean } | null;

export function ContactsScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const ownPhone = useSession((s) => s.account?.phoneNumber);
  const contacts = useOnboardingStore((s) => s.contacts);
  const setContacts = useOnboardingStore((s) => s.setContacts);
  const serverErrors = useOnboardingStore((s) => s.serverErrors);
  const setServerErrors = useOnboardingStore((s) => s.setServerErrors);
  const clearServerErrors = useOnboardingStore((s) => s.clearServerErrors);
  const submit = useSubmitOnboarding();
  const [touched, setTouched] = useState<Record<string, boolean>>({});
  const [failure, setFailure] = useState<Failure>(null);

  const validation = validateContacts(contacts, ownPhone);
  // Lỗi định dạng chỉ hiện ở ô đã chạm (rời ô); trùng số hiện ngay; lỗi server luôn hiện
  const rows: ContactErrors = {};
  Object.entries(validation.rows).forEach(([i, row]) => {
    const visible = Object.entries(row).filter(([field]) => touched[`${i}.${field}`]);
    if (visible.length > 0) {
      rows[Number(i)] = Object.fromEntries(visible);
    }
  });
  Object.entries(validation.conflicts).forEach(([i, row]) => {
    rows[Number(i)] = { ...rows[Number(i)], ...row };
  });
  Object.entries(serverErrors.contacts).forEach(([i, row]) => {
    rows[Number(i)] = { ...rows[Number(i)], ...row };
  });
  const valid = !hasErrors(validation.rows) && validation.list === null && !hasErrors(serverErrors.contacts);

  const onSubmit = async () => {
    if (!valid || submit.isPending) {
      return;
    }
    setFailure(null);
    try {
      await submit.mutateAsync();
      router.replace(ONBOARDING_PATHS.device);
    } catch (e) {
      handleError(e);
    }
  };

  const handleError = (e: unknown) => {
    if (!isApiError(e)) {
      setFailure({ message: getErrorMessage(e), retry: true });
      return;
    }
    switch (e.code) {
      case ErrorCode.ONBOARDING_REQUIRED:
        return; // _layout quay về B1
      case UserError.ONBOARDING_ALREADY_COMPLETED:
        useOnboardingStore.getState().reset();
        useSession.getState().completeOnboarding();
        router.replace(HOME_PATH);
        return;
      case UserError.EMERGENCY_CONTACT_DUPLICATE_PHONE:
      case UserError.EMERGENCY_CONTACT_SAME_AS_OWN_PHONE: {
        const kind = e.code === UserError.EMERGENCY_CONTACT_DUPLICATE_PHONE ? 'duplicate' : 'own';
        const conflict = findPhoneConflictRows(contacts, kind, ownPhone);
        if (conflict.length === 0) {
          setServerErrors({ contactsList: e.message });
        } else {
          setServerErrors({
            contacts: Object.fromEntries(conflict.map((i) => [i, { phoneNumber: e.message }])),
          });
        }
        return;
      }
      case UserError.MEDICAL_CONDITION_INVALID:
      case UserError.MEDICAL_CONDITION_INCONSISTENT:
        setServerErrors({ health: { conditions: e.message } });
        router.dismissTo(ONBOARDING_PATHS.health);
        return;
      case ErrorCode.VALIDATION_FAILED: {
        const mapped = mapOnboardingFieldErrors(e.fieldErrors);
        setServerErrors({
          personal: mapped.personal,
          health: mapped.health,
          contacts: mapped.contacts,
          contactsList: mapped.contactsList,
        });
        if (mapped.step === 'personal') {
          router.dismissTo(ONBOARDING_PATHS.personal);
        } else if (mapped.step === 'health') {
          router.dismissTo(ONBOARDING_PATHS.health);
        } else if (mapped.step === null) {
          setFailure({ message: mapped.general[0] ?? e.message, retry: false });
        }
        return;
      }
      default:
        if (e.isNetwork || e.isServerError) {
          setFailure({ message: getErrorMessage(e), retry: true });
        } else if (e.code === ErrorCode.TOO_MANY_REQUESTS) {
          toast.error(getErrorMessage(e));
        } else {
          setFailure({ message: getErrorMessage(e), retry: false });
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
          disabled={!valid}
          loading={submit.isPending}
          onPress={() => void onSubmit()}
          testID="contacts-submit"
        />
      }
    >
      <Text variant="h1" accessibilityRole="header">
        {t('onboarding.contacts.title')}
      </Text>
      <Text variant="bodySm" color={colors.ink2}>
        {t('onboarding.contacts.description')}
      </Text>
      <EmergencyContactsForm
        value={contacts}
        onChange={(next) => {
          setContacts(next);
          if (hasErrors(serverErrors.contacts) || serverErrors.contactsList) {
            clearServerErrors('contacts');
          }
          setFailure(null);
        }}
        errors={rows}
        listError={serverErrors.contactsList}
        onBlurField={(index: number, field: ContactField) => setTouched((s) => ({ ...s, [`${index}.${field}`]: true }))}
      />
      {failure ? (
        <View style={styles.failure} accessibilityRole="alert" testID="contacts-failure">
          <Text variant="bodySm" weight="semibold" color={colors.dangerText}>
            {failure.message}
          </Text>
          {failure.retry ? (
            <Button
              title={t('common.retry')}
              variant="secondary"
              loading={submit.isPending}
              onPress={() => void onSubmit()}
              testID="contacts-retry"
            />
          ) : null}
        </View>
      ) : null}
    </Screen>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    content: { gap: spacing.lg, paddingTop: spacing.xl },
    failure: {
      gap: spacing.sm,
      padding: spacing.md + spacing.xxs,
      borderRadius: radius.card,
      backgroundColor: colors.dangerSoft,
      borderWidth: sizes.border,
      borderColor: colors.dangerSoft,
    },
  });
}
