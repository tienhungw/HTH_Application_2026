import { useState } from 'react';
import { StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { Button, Screen, Text } from '@/components/ui';
import { spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';

/**
 * Lỗi mạng / máy chủ khi kiểm tra phiên lúc mở app: báo lỗi và nút Thử lại. KHÔNG đăng xuất (token vẫn giữ).
 */
export function BootErrorScreen({ onRetry }: { onRetry: () => void }) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const [pressed, setPressed] = useState(false);
  return (
    <Screen edges={['top', 'bottom']} contentStyle={styles.content}>
      <View style={styles.box} accessibilityRole="alert">
        <Text variant="title" align="center">
          {t('auth.boot.title')}
        </Text>
        <Text variant="bodySm" color={colors.muted} align="center">
          {t('auth.boot.message')}
        </Text>
        <Button
          title={t('common.retry')}
          variant="secondary"
          loading={pressed}
          onPress={() => {
            setPressed(true);
            onRetry();
            setTimeout(() => setPressed(false), 600);
          }}
          style={styles.button}
          testID="boot-retry"
        />
      </View>
    </Screen>
  );
}

function useStyles() {
  return StyleSheet.create({
    content: { justifyContent: 'center' },
    box: { alignItems: 'center', gap: spacing.sm },
    button: { marginTop: spacing.md, alignSelf: 'stretch' },
  });
}
