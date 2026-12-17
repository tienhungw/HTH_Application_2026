import type { ReactNode } from 'react';
import { KeyboardAvoidingView, ScrollView, StyleSheet, View, type StyleProp, type ViewStyle } from 'react-native';
import { SafeAreaView, type Edge } from 'react-native-safe-area-context';
import { spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { Text } from './Text';

/**
 * Khung màn: safe area + nền paper, lề 20. scroll: nội dung cuộn (form dài). title: tiêu đề h1 ở đầu màn.
 * footer: nút chính ghim dưới đáy, luôn có lề 20 (kể cả padded={false}), bàn phím không che (KeyboardAvoidingView).
 */
export type ScreenProps = {
  children?: ReactNode;
  /** Thanh trên (Header) nằm ngoài lề 20 của nội dung. */
  header?: ReactNode;
  /** Vùng ghim dưới đáy (nút chính), nằm ngoài phần cuộn, được đẩy lên trên bàn phím. */
  footer?: ReactNode;
  title?: string;
  scroll?: boolean;
  padded?: boolean;
  edges?: Edge[];
  contentStyle?: StyleProp<ViewStyle>;
  testID?: string;
};

export function Screen({
  children,
  header,
  footer,
  title,
  scroll = false,
  padded = true,
  edges = ['top'],
  contentStyle,
  testID,
}: ScreenProps) {
  const styles = useStyles();
  const { colors: activeColors } = useTheme();
  const inner = (
    <>
      {title ? (
        <Text variant="h1" accessibilityRole="header" style={styles.title}>
          {title}
        </Text>
      ) : null}
      {children}
    </>
  );
  return (
    <SafeAreaView style={[styles.safe, { backgroundColor: activeColors.paper }]} edges={edges} testID={testID}>
      <KeyboardAvoidingView style={styles.flex} behavior="height">
        {header}
        {scroll ? (
          <ScrollView
            style={styles.flex}
            contentContainerStyle={[styles.scroll, padded && styles.padded, contentStyle]}
            keyboardShouldPersistTaps="handled"
          >
            {inner}
          </ScrollView>
        ) : (
          <View style={[styles.flex, padded && styles.padded, contentStyle]}>{inner}</View>
        )}
        {footer ? (
          <View style={[styles.footer, styles.padded, { backgroundColor: activeColors.paper }]}>{footer}</View>
        ) : null}
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    safe: { flex: 1, backgroundColor: colors.paper },
    flex: { flex: 1 },
    padded: { paddingHorizontal: spacing.screen },
    scroll: { flexGrow: 1, paddingBottom: spacing.xxxl },
    title: { marginTop: spacing.sm, marginBottom: spacing.md },
    footer: { paddingTop: spacing.md, paddingBottom: spacing.lg, gap: spacing.xs, backgroundColor: colors.paper },
  });
}
