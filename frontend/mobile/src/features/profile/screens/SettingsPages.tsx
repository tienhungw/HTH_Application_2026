import { useCallback, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Linking, StyleSheet, View } from 'react-native';
import { useFocusEffect } from 'expo-router';
import { Camera } from 'expo-camera';
import { getRecordingPermissionsAsync } from 'expo-audio';
import { getMediaLibraryPermissionsAsync } from 'expo-image-picker';
import { getForegroundPermissionsAsync } from 'expo-location';
import { getPermissionsAsync as getNotificationPermissionsAsync } from 'expo-notifications';
import { Button, Icon, Text, type IconName } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { useSession } from '@/stores/session';
import { ChangePasswordSheet } from '../components/ChangePasswordSheet';
import {
  ChangeEmailSheet,
  ChangePhoneSheet,
  DeleteAccountSheet,
  FeedbackSheet,
  LinkedAccountsSheet,
  SosHistorySheet,
} from '../components/AccountSheets';
import { SettingsGroup, SettingsPage, SettingsRow, TextBlock } from '../components/SettingsParts';

/** Quản lý tài khoản: mật khẩu, số điện thoại, email, tài khoản liên kết, xóa tài khoản. */
export function ManageAccountScreen() {
  const { t } = useTranslation();
  const account = useSession((state) => state.account);
  const hasPassword = account?.hasPassword ?? true;
  const [open, setOpen] = useState<'password' | 'phone' | 'email' | 'linked' | 'delete' | null>(null);
  const toPassword = () => setOpen('password');
  return (
    <SettingsPage title={t('profile.settings.manageAccount')} testID="manage-account-screen">
      <SettingsGroup title={t('profile.settings.security')}>
        <SettingsRow
          icon="lock"
          label={t(hasPassword ? 'profile.password.change' : 'profile.password.set')}
          onPress={() => setOpen('password')}
          testID="manage-password"
        />
        <SettingsRow
          icon="phone"
          label={t('profile.accountActions.changePhone')}
          value={account?.phoneNumber ?? ''}
          onPress={() => setOpen('phone')}
          testID="manage-phone"
        />
        <SettingsRow
          icon="mail"
          label={t('profile.accountActions.changeEmail')}
          value={account?.email ?? ''}
          onPress={() => setOpen('email')}
          testID="manage-email"
        />
        <SettingsRow
          icon="link"
          label={t('profile.accountActions.linkedAccounts')}
          onPress={() => setOpen('linked')}
          testID="manage-linked"
        />
      </SettingsGroup>
      <SettingsGroup title={t('profile.settings.dangerZone')}>
        <SettingsRow
          icon="trash"
          label={t('profile.accountActions.deleteTitle')}
          danger
          onPress={() => setOpen('delete')}
          testID="manage-delete"
        />
      </SettingsGroup>
      {open === 'password' ? <ChangePasswordSheet visible onClose={() => setOpen(null)} /> : null}
      {open === 'phone' ? <ChangePhoneSheet visible onClose={() => setOpen(null)} onSetPassword={toPassword} /> : null}
      {open === 'email' ? <ChangeEmailSheet visible onClose={() => setOpen(null)} onSetPassword={toPassword} /> : null}
      {open === 'linked' ? (
        <LinkedAccountsSheet visible onClose={() => setOpen(null)} onSetPassword={toPassword} />
      ) : null}
      {open === 'delete' ? (
        <DeleteAccountSheet visible onClose={() => setOpen(null)} onSetPassword={toPassword} />
      ) : null}
    </SettingsPage>
  );
}

type PermissionKey = 'location' | 'notifications' | 'camera' | 'photos' | 'microphone';
type PermissionState = 'granted' | 'denied' | 'undetermined';
const PERMISSIONS: { key: PermissionKey; icon: IconName; check: () => Promise<{ status: string }> }[] = [
  { key: 'location', icon: 'locate', check: getForegroundPermissionsAsync },
  { key: 'notifications', icon: 'bell', check: getNotificationPermissionsAsync },
  { key: 'camera', icon: 'camera', check: () => Camera.getCameraPermissionsAsync() },
  { key: 'photos', icon: 'image', check: () => getMediaLibraryPermissionsAsync() },
  { key: 'microphone', icon: 'mic', check: getRecordingPermissionsAsync },
];

/**
 * Quyền riêng tư: app không có cài đặt riêng tư trên máy chủ, nên màn này cho biết app dùng những quyền nào của máy, để
 * làm gì, trạng thái hiện tại, và mở Cài đặt của máy để bật / tắt. Kèm chính sách bảo mật.
 */
export function PrivacyScreen() {
  const { t } = useTranslation();
  const styles = useStyles();
  const { colors } = useTheme();
  const [status, setStatus] = useState<Partial<Record<PermissionKey, PermissionState>>>({});

  // Đọc lại mỗi lần quay về màn (người dùng vừa đổi quyền trong Cài đặt máy)
  useFocusEffect(
    useCallback(() => {
      let alive = true;
      void Promise.all(
        PERMISSIONS.map(async (p) => {
          try {
            const res = await p.check();
            return [p.key, (res.status as PermissionState) ?? 'undetermined'] as const;
          } catch {
            return [p.key, 'undetermined'] as const;
          }
        }),
      ).then((entries) => {
        if (alive) {
          setStatus(Object.fromEntries(entries));
        }
      });
      return () => {
        alive = false;
      };
    }, []),
  );

  return (
    <SettingsPage title={t('profile.settings.privacy')} testID="privacy-screen">
      <Text style={styles.intro}>{t('profile.privacy.intro')}</Text>
      <SettingsGroup title={t('profile.privacy.permissions')}>
        {PERMISSIONS.map((p, i) => {
          const s = status[p.key];
          return (
            <View key={p.key} style={[styles.permRow, i > 0 && styles.divider]} testID={`permission-${p.key}`}>
              <Icon name={p.icon} size={sizes.icon} color={colors.primary} />
              <View style={styles.flex}>
                <Text style={styles.permName}>{t(`profile.privacy.${p.key}.name`)}</Text>
                <Text style={styles.permWhy}>{t(`profile.privacy.${p.key}.why`)}</Text>
              </View>
              <Text style={[styles.permStatus, s === 'granted' ? styles.on : styles.off]}>
                {s ? t(`profile.privacy.status.${s}`) : '…'}
              </Text>
            </View>
          );
        })}
      </SettingsGroup>
      <Button
        title={t('profile.privacy.openSettings')}
        variant="secondary"
        size="lg"
        onPress={() => void Linking.openSettings()}
        testID="privacy-open-settings"
      />
      <SettingsGroup title={t('profile.privacy.policyTitle')}>
        <TextBlock title={t('profile.privacy.dataTitle')} body={t('profile.privacy.dataBody')} />
        <TextBlock title={t('profile.privacy.shareTitle')} body={t('profile.privacy.shareBody')} />
        <TextBlock title={t('profile.privacy.deleteTitle')} body={t('profile.privacy.deleteBody')} />
      </SettingsGroup>
    </SettingsPage>
  );
}

/** Trung tâm hỗ trợ: câu hỏi thường gặp (nội dung tạm), gửi góp ý / báo lỗi, lịch sử SOS. */
export function SupportScreen() {
  const { t } = useTranslation();
  const [open, setOpen] = useState<'feedback' | 'sos' | null>(null);
  return (
    <SettingsPage title={t('profile.settings.support')} testID="support-screen">
      <SettingsGroup title={t('profile.support.actions')}>
        <SettingsRow
          icon="chat"
          label={t('profile.feedback.title')}
          onPress={() => setOpen('feedback')}
          testID="support-feedback"
        />
        <SettingsRow
          icon="shield"
          label={t('profile.settings.sosHistory')}
          onPress={() => setOpen('sos')}
          testID="support-sos"
        />
      </SettingsGroup>
      <SettingsGroup title={t('profile.support.faq')}>
        {(['run', 'device', 'club', 'sos'] as const).map((key) => (
          <TextBlock key={key} title={t(`profile.support.q.${key}`)} body={t(`profile.support.a.${key}`)} />
        ))}
      </SettingsGroup>
      {open === 'feedback' ? <FeedbackSheet visible onClose={() => setOpen(null)} /> : null}
      {open === 'sos' ? <SosHistorySheet visible onClose={() => setOpen(null)} /> : null}
    </SettingsPage>
  );
}

/** Điều khoản sử dụng: nội dung tạm, sẽ thay bằng bản chính thức. */
export function TermsScreen() {
  const { t } = useTranslation();
  return (
    <SettingsPage title={t('profile.settings.terms')} testID="terms-screen">
      <SettingsGroup>
        {(['use', 'account', 'health', 'content', 'change'] as const).map((key) => (
          <TextBlock key={key} title={t(`profile.terms.${key}.title`)} body={t(`profile.terms.${key}.body`)} />
        ))}
      </SettingsGroup>
    </SettingsPage>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    flex: { flex: 1 },
    intro: { fontFamily: fonts.regular, fontSize: fontSizes.md, lineHeight: fontSizes.md * 1.5, color: colors.muted },
    permRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.md, padding: spacing.lg },
    divider: { borderTopWidth: sizes.border, borderTopColor: colors.line },
    permName: { fontFamily: fonts.semibold, fontSize: fontSizes.md, color: colors.ink },
    permWhy: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
    permStatus: {
      fontFamily: fonts.semibold,
      fontSize: fontSizes.xs,
      paddingHorizontal: spacing.sm,
      paddingVertical: spacing.xxs,
      borderRadius: radius.pill,
      overflow: 'hidden',
    },
    on: { color: colors.successText, backgroundColor: colors.successSoft },
    off: { color: colors.muted, backgroundColor: colors.chip },
  });
}
