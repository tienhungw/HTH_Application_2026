import type { ReactNode } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { router } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { fonts, fontSizes, sizes, spacing } from '@/constants/theme';
import { Icon } from './Icon';
import { Text } from './Text';
import { useTheme } from '@/hooks/useTheme';

/**
 * Thanh trên 56 (A2–A7, H5): nút quay lại 44 × 44 (lề 8), tiêu đề 20/700 tùy chọn. Không truyền onBack thì router.back().
 */
export type HeaderProps = { title?: string; onBack?: () => void; showBack?: boolean; right?: ReactNode };

export function Header({ title, onBack, showBack = true, right }: HeaderProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  return (
    <View style={styles.header}>
      {showBack ? (
        <Pressable
          testID="header-back"
          accessibilityRole="button"
          accessibilityLabel={t('common.back')}
          onPress={onBack ?? (() => (router.canGoBack() ? router.back() : undefined))}
          style={styles.back}
        >
          <Icon name="back" color={colors.ink} />
        </Pressable>
      ) : null}
      {title ? (
        <Text accessibilityRole="header" style={styles.title} numberOfLines={1}>
          {title}
        </Text>
      ) : (
        <View style={styles.flex} />
      )}
      {right ? <View style={styles.right}>{right}</View> : null}
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    header: {
      height: sizes.header,
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.xs,
      paddingHorizontal: spacing.sm,
    },
    back: { width: sizes.touch, height: sizes.touch, alignItems: 'center', justifyContent: 'center' },
    title: { flex: 1, fontFamily: fonts.bold, fontSize: fontSizes.xxl, color: colors.ink },
    right: { alignSelf: 'stretch', justifyContent: 'center' }, // Tag có alignSelf flex-start: bọc để luôn canh giữa dọc
    flex: { flex: 1 },
  });
}
