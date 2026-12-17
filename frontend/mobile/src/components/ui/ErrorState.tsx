import type { ReactNode } from 'react';
import { StyleSheet, View } from 'react-native';
import { radius, sizes, spacing } from '@/constants/theme';
import { Button } from './Button';
import { Text } from './Text';
import { useTheme } from '@/hooks/useTheme';

/**
 * Trạng thái lỗi của một màn / một vùng (theo States.dc.html: viên "Mất kết nối" nền dangerSoft, chấm đỏ; chữ ngắn;
 * nút hành động). offline: mất mạng / hết thời gian chờ. Nút phụ (secondaryLabel) cho "Về chọn mục tiêu"...
 */
export type ErrorStateProps = {
  title: string;
  message?: string;
  /** Viên trạng thái nhỏ phía trên tiêu đề ("Mất kết nối"). */
  badge?: string;
  actionLabel?: string;
  onAction?: () => void;
  secondaryLabel?: string;
  onSecondary?: () => void;
  children?: ReactNode;
  testID?: string;
};

export function ErrorState({
  title,
  message,
  badge,
  actionLabel,
  onAction,
  secondaryLabel,
  onSecondary,
  children,
  testID = 'error-state',
}: ErrorStateProps) {
  const styles = useStyles();
  const { colors } = useTheme();
  return (
    <View style={styles.wrap} accessibilityRole="alert" testID={testID}>
      {badge ? (
        <View style={styles.badge}>
          <View style={styles.dot} />
          <Text variant="caption" weight="bold" color={colors.dangerText}>
            {badge}
          </Text>
        </View>
      ) : null}
      <Text variant="title" align="center">
        {title}
      </Text>
      {message ? (
        <Text variant="bodySm" color={colors.muted} align="center">
          {message}
        </Text>
      ) : null}
      {children}
      {actionLabel && onAction ? (
        <Button title={actionLabel} onPress={onAction} style={styles.button} testID={`${testID}-action`} />
      ) : null}
      {secondaryLabel && onSecondary ? (
        <Button
          title={secondaryLabel}
          variant="secondary"
          onPress={onSecondary}
          style={styles.button}
          testID={`${testID}-secondary`}
        />
      ) : null}
    </View>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    wrap: { alignItems: 'center', justifyContent: 'center', gap: spacing.sm, padding: spacing.xxl },
    badge: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.xs + spacing.xxs,
      paddingVertical: spacing.xs + spacing.xxs,
      paddingHorizontal: spacing.sm + spacing.xxs,
      borderRadius: radius.pill,
      backgroundColor: colors.dangerSoft,
      marginBottom: spacing.xs,
    },
    dot: { width: 7, height: 7, borderRadius: radius.pill, backgroundColor: colors.danger },
    button: { alignSelf: 'stretch', marginTop: spacing.xs, minHeight: sizes.button },
  });
}
