import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Image, Linking, Pressable, StyleSheet, View } from 'react-native';
import { router } from 'expo-router';
import Constants from 'expo-constants';
import { Button, Dialog, Icon, Sheet, Text, toast } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { signOut } from '@/features/auth';
import { useDeviceReadiness } from '@/features/device';
import { getErrorMessage } from '@/lib/errors';
import { queryClient } from '@/lib/query-client';
import { useSettings } from '@/stores/settings';
import { SettingsGroup, SettingsPage, SettingsRow } from '../components/SettingsParts';
import { useUpdateProfile } from '../hooks';

/**
 * Cài đặt (bánh răng ở trang cá nhân):
 * - Quản lý tài khoản: Thông tin tài khoản (xem + sửa), Quản lý tài khoản (mật khẩu, SĐT, email, liên kết, xóa).
 * - Tùy chọn ứng dụng: Kết nối thiết bị, Ngôn ngữ (vi / en, lưu lên hồ sơ), Giao diện, Thông báo, Quyền riêng tư,
 *   Trung tâm hỗ trợ, Điều khoản.
 * - Đăng xuất (hỏi lại), logo + phiên bản.
 */
const APP_ICON = require('../../../../assets/images/icon.png');
const themes = ['light', 'dark', 'system'] as const;

export function SettingsScreen() {
  const { t } = useTranslation();
  const styles = useStyles();
  const { colors } = useTheme();
  const settings = useSettings();
  const updateProfile = useUpdateProfile();
  const device = useDeviceReadiness();
  const [sheet, setSheet] = useState<'language' | 'theme' | null>(null);
  const [confirmSignOut, setConfirmSignOut] = useState(false);

  const changeLanguage = async (language: 'vi' | 'en') => {
    if (language === settings.language) {
      setSheet(null);
      return;
    }
    try {
      await updateProfile.mutateAsync({ language });
      await settings.setLanguage(language);
      await queryClient.invalidateQueries();
      setSheet(null);
    } catch (error) {
      toast.error(getErrorMessage(error));
    }
  };

  return (
    <SettingsPage title={t('profile.settings.title')} testID="settings-screen">
      <SettingsGroup title={t('profile.settings.accountGroup')}>
        <SettingsRow
          icon="user"
          label={t('profile.edit.title')}
          onPress={() => router.push('/account/info')}
          testID="settings-account-info"
        />
        <SettingsRow
          icon="userCog"
          label={t('profile.settings.manageAccount')}
          onPress={() => router.push('/account/manage')}
          testID="settings-manage"
        />
      </SettingsGroup>

      <SettingsGroup title={t('profile.settings.appGroup')}>
        <SettingsRow
          icon="link"
          label={t('profile.settings.device')}
          value={
            device === 'ready'
              ? t('profile.settings.deviceOn')
              : device === 'loading'
                ? ''
                : t('profile.settings.deviceOff')
          }
          onPress={() => router.push('/account/device')}
          testID="settings-device"
        />
        <SettingsRow
          icon="globe"
          label={t('profile.settings.language')}
          value={settings.language === 'vi' ? t('profile.settings.vietnamese') : t('profile.settings.english')}
          onPress={() => setSheet('language')}
          testID="settings-language"
        />
        <SettingsRow
          icon="moon"
          label={t('profile.settings.appearance')}
          value={t(`profile.settings.theme.${settings.themeMode}`)}
          onPress={() => setSheet('theme')}
          testID="settings-theme"
        />
        <SettingsRow
          icon="bell"
          label={t('profile.settings.notifications')}
          onPress={() => void Linking.openSettings()}
          testID="settings-notifications"
        />
        <SettingsRow
          icon="shield"
          label={t('profile.settings.privacy')}
          onPress={() => router.push('/account/privacy')}
          testID="settings-privacy"
        />
        <SettingsRow
          icon="headset"
          label={t('profile.settings.support')}
          onPress={() => router.push('/account/support')}
          testID="settings-support"
        />
        <SettingsRow
          icon="book"
          label={t('profile.settings.terms')}
          onPress={() => router.push('/account/terms')}
          testID="settings-terms"
        />
      </SettingsGroup>

      <Pressable
        accessibilityRole="button"
        onPress={() => setConfirmSignOut(true)}
        style={({ pressed }) => [styles.signOut, pressed && styles.pressed]}
        testID="settings-sign-out"
      >
        <Icon name="logout" color={colors.dangerText} />
        <Text style={styles.signOutText}>{t('auth.logout')}</Text>
      </Pressable>

      <View style={styles.brand}>
        <Image source={APP_ICON} style={styles.logo} />
        <Text style={styles.brandName}>{t('common.appName')}</Text>
        <Text style={styles.version}>
          {t('profile.settings.version', { version: Constants.expoConfig?.version ?? '—' })}
        </Text>
      </View>

      <Sheet visible={sheet === 'language'} onClose={() => setSheet(null)} title={t('profile.settings.language')}>
        {(['vi', 'en'] as const).map((lang) => (
          <Button
            key={lang}
            title={lang === 'vi' ? t('profile.settings.vietnamese') : t('profile.settings.english')}
            variant={settings.language === lang ? 'primary' : 'secondary'}
            onPress={() => void changeLanguage(lang)}
            loading={updateProfile.isPending && settings.language !== lang}
            testID={`language-${lang}`}
          />
        ))}
      </Sheet>
      <Sheet visible={sheet === 'theme'} onClose={() => setSheet(null)} title={t('profile.settings.appearance')}>
        {themes.map((mode) => (
          <Button
            key={mode}
            title={t(`profile.settings.theme.${mode}`)}
            variant={settings.themeMode === mode ? 'primary' : 'secondary'}
            onPress={() => {
              void settings.setThemeMode(mode);
              setSheet(null);
            }}
          />
        ))}
      </Sheet>
      <Dialog
        visible={confirmSignOut}
        title={t('profile.signOutTitle')}
        message={t('profile.signOutMessage')}
        confirmLabel={t('auth.logout')}
        cancelLabel={t('common.cancel')}
        onCancel={() => setConfirmSignOut(false)}
        onConfirm={() => {
          setConfirmSignOut(false);
          void signOut();
        }}
        testID="sign-out-dialog"
      />
    </SettingsPage>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    pressed: { opacity: 0.85 },
    signOut: {
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'center',
      gap: spacing.sm,
      height: sizes.buttonLg + spacing.xs,
      borderRadius: radius.input,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
    },
    signOutText: { fontFamily: fonts.semibold, fontSize: fontSizes.lg, color: colors.dangerText },
    brand: { alignItems: 'center', gap: spacing.xs, paddingTop: spacing.md },
    logo: { width: 56, height: 56, borderRadius: radius.card },
    brandName: { fontFamily: fonts.number, fontSize: fontSizes.h2, color: colors.primary },
    version: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted },
  });
}
