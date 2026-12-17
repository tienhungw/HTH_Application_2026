import type { ReactNode } from 'react';
import { Modal, Pressable, StyleSheet, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useTranslation } from 'react-i18next';
import { overlay, radius, spacing } from '@/constants/theme';
import { Text } from './Text';
import { useTheme } from '@/hooks/useTheme';

/**
 * Bottom sheet: trượt từ dưới lên trên nền tối, bo góc trên 18, nền trắng; chạm nền tối hoặc nút Back để đóng.
 */
export type SheetProps = {
  visible: boolean;
  onClose: () => void;
  title?: string;
  children?: ReactNode;
  testID?: string;
};

export function Sheet({ visible, onClose, title, children, testID }: SheetProps) {
  const styles = useStyles();
  const insets = useSafeAreaInsets();
  const { t } = useTranslation();
  return (
    <Modal visible={visible} transparent animationType="slide" onRequestClose={onClose} statusBarTranslucent>
      <View style={styles.backdrop} testID={testID}>
        <Pressable style={StyleSheet.absoluteFill} onPress={onClose} accessibilityLabel={t('common.close')} />
        <View style={[styles.sheet, { paddingBottom: insets.bottom + spacing.xl }]}>
          <View style={styles.handle} />
          {title ? (
            <Text variant="title" accessibilityRole="header" style={styles.title}>
              {title}
            </Text>
          ) : null}
          {children}
        </View>
      </View>
    </Modal>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    backdrop: { flex: 1, justifyContent: 'flex-end', backgroundColor: overlay },
    sheet: {
      backgroundColor: colors.surface,
      borderTopLeftRadius: radius.cardLg,
      borderTopRightRadius: radius.cardLg,
      paddingHorizontal: spacing.screen,
      paddingTop: spacing.sm,
      gap: spacing.md,
    },
    handle: {
      alignSelf: 'center',
      width: spacing.xxxl + spacing.sm,
      height: spacing.xs,
      borderRadius: radius.pill,
      backgroundColor: colors.inputBorder,
      marginBottom: spacing.sm,
    },
    title: { marginBottom: spacing.xs },
  });
}
