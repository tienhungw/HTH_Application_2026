import { Modal, StyleSheet, View } from 'react-native';
import { overlay, radius, spacing } from '@/constants/theme';
import { Button, type ButtonVariant } from './Button';
import { Text } from './Text';
import { useTheme } from '@/hooks/useTheme';

/**
 * Hộp thoại giữa màn: nền trắng bo 18, tiêu đề 18/600, nội dung 15, nút xác nhận (và nút hủy tùy chọn).
 * Dùng cho "Tài khoản của bạn vừa đăng nhập trên thiết bị khác", xác nhận xóa...
 */
export type DialogProps = {
  visible: boolean;
  title: string;
  message?: string;
  confirmLabel: string;
  onConfirm: () => void;
  cancelLabel?: string;
  onCancel?: () => void;
  confirmVariant?: ButtonVariant;
  testID?: string;
};

export function Dialog({
  visible,
  title,
  message,
  confirmLabel,
  onConfirm,
  cancelLabel,
  onCancel,
  confirmVariant = 'primary',
  testID,
}: DialogProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  return (
    <Modal
      visible={visible}
      transparent
      animationType="fade"
      onRequestClose={onCancel ?? onConfirm}
      statusBarTranslucent
    >
      <View style={styles.backdrop}>
        <View style={styles.card} testID={testID} accessibilityRole="alert">
          <Text variant="title">{title}</Text>
          {message ? (
            <Text variant="bodySm" color={colors.ink2}>
              {message}
            </Text>
          ) : null}
          <View style={styles.actions}>
            {cancelLabel && onCancel ? (
              <Button title={cancelLabel} variant="secondary" onPress={onCancel} style={styles.action} />
            ) : null}
            <Button title={confirmLabel} variant={confirmVariant} onPress={onConfirm} style={styles.action} />
          </View>
        </View>
      </View>
    </Modal>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    backdrop: {
      flex: 1,
      alignItems: 'center',
      justifyContent: 'center',
      backgroundColor: overlay,
      padding: spacing.xxl,
    },
    card: {
      width: '100%',
      backgroundColor: colors.surface,
      borderRadius: radius.cardLg,
      padding: spacing.xl,
      gap: spacing.md,
    },
    actions: { flexDirection: 'row', gap: spacing.sm, marginTop: spacing.sm },
    action: { flex: 1 },
  });
}
