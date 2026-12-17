import { useCallback, useState } from 'react';
import { BackHandler, StyleSheet, View } from 'react-native';
import { router, useFocusEffect } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { Button, Icon, Screen, Text } from '@/components/ui';
import { radius, sizes, spacing } from '@/constants/theme';
import { DeviceCodeForm } from '@/features/device';
import { HOME_PATH } from '../paths';
import { useTheme } from '@/hooks/useTheme';

/**
 * B4 Kết nối thiết bị đo (B4-Device.dc.html, "Bước 4/4 · Đã lưu thông tin"). Onboarding đã gửi xong ở B3, nên thoát
 * app ở đây thì lần sau vào thẳng Trang chủ. DeviceCodeForm dùng chung với D1; nút phụ "Bỏ qua, kết nối sau".
 * Ghép thành công → màn "Kết nối thành công" → Trang chủ. Nút back hệ thống = bỏ qua (không quay lại B3 đã gửi).
 */
export function DeviceStepScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const [paired, setPaired] = useState(false);
  const goHome = useCallback(() => router.replace(HOME_PATH), []);

  useFocusEffect(
    useCallback(() => {
      const sub = BackHandler.addEventListener('hardwareBackPress', () => {
        goHome();
        return true;
      });
      return () => sub.remove();
    }, [goHome]),
  );

  if (paired) {
    return (
      <Screen
        edges={['bottom']}
        contentStyle={styles.success}
        footer={<Button title={t('onboarding.device.goHome')} size="lg" onPress={goHome} testID="device-step-home" />}
        testID="device-step-success"
      >
        <View style={styles.successIcon}>
          <Icon name="check" size={sizes.icon + 8} color={colors.white} />
        </View>
        <Text variant="h1" align="center" accessibilityRole="header">
          {t('onboarding.device.successTitle')}
        </Text>
        <Text variant="bodySm" color={colors.ink2} align="center">
          {t('onboarding.device.successMessage')}
        </Text>
      </Screen>
    );
  }

  return (
    <Screen scroll edges={['bottom']} contentStyle={styles.content}>
      <Text variant="h1" accessibilityRole="header">
        {t('onboarding.device.title')}
      </Text>
      <Text variant="bodySm" color={colors.ink2}>
        {t('onboarding.device.description')}
      </Text>
      <DeviceCodeForm onPaired={() => setPaired(true)}>
        <Button
          title={t('onboarding.device.skip')}
          variant="outline"
          onPress={goHome}
          style={styles.skip}
          testID="device-step-skip"
        />
      </DeviceCodeForm>
    </Screen>
  );
}

const SUCCESS_ICON = 72;

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    content: { gap: spacing.lg + spacing.xxs, paddingTop: spacing.xxl },
    skip: { borderWidth: 0 },
    success: { justifyContent: 'center', alignItems: 'center', gap: spacing.md },
    successIcon: {
      width: SUCCESS_ICON,
      height: SUCCESS_ICON,
      borderRadius: radius.pill,
      backgroundColor: colors.success,
      alignItems: 'center',
      justifyContent: 'center',
      marginBottom: spacing.sm,
    },
  });
}
