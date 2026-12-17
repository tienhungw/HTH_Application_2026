import { useEffect, useState } from 'react';
import { StyleSheet, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useTranslation } from 'react-i18next';
import { spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { appEvents } from '@/lib/events';
import { Text } from './Text';

export function OfflineBanner() {
  const [offline, setOffline] = useState(false);
  const insets = useSafeAreaInsets();
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = createStyles(colors);
  useEffect(
    () =>
      appEvents.on((event) => {
        if (event === 'networkUnavailable') setOffline(true);
        if (event === 'networkAvailable') setOffline(false);
      }),
    [],
  );
  if (!offline) return null;
  return (
    <View pointerEvents="none" style={[styles.banner, { top: insets.top + spacing.xs }]}>
      <Text variant="bodySm" color={colors.dangerText}>
        {t('errors.offlineBanner')}
      </Text>
    </View>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    banner: {
      position: 'absolute',
      zIndex: 50,
      alignSelf: 'center',
      backgroundColor: colors.dangerSoft,
      paddingHorizontal: spacing.lg,
      paddingVertical: spacing.sm,
      borderRadius: 10,
    },
  });
