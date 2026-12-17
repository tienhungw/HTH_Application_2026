import { useEffect } from 'react';
import { Pressable, StyleSheet } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { create } from 'zustand';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { Text } from './Text';
import { useTheme } from '@/hooks/useTheme';

/**
 * Thông báo ngắn ở đáy màn (thành công, lỗi mạng, 1006 "Thao tác quá nhanh"...). Gọi từ đâu cũng được: toast.show(...).
 * Trạng thái giữ ngay trong file này (components/ không được import stores/). Tự ẩn sau 3,5 giây, chạm để đóng.
 * Lỗi nền đỏ (đỏ chỉ cho lỗi), còn lại nền mực chữ trắng.
 */
export type ToastTone = 'info' | 'error';
type ToastItem = { id: number; message: string; tone: ToastTone };

const DURATION_MS = 3500;
let nextId = 1;

const useToastState = create<{ current: ToastItem | null }>(() => ({ current: null }));

export const toast = {
  show(message: string, tone: ToastTone = 'info') {
    useToastState.setState({ current: { id: nextId++, message, tone } });
  },
  error(message: string) {
    toast.show(message, 'error');
  },
  hide(id?: number) {
    const current = useToastState.getState().current;
    if (current && (id === undefined || current.id === id)) {
      useToastState.setState({ current: null });
    }
  },
  /** Cho test: thông báo đang hiện. */
  current: () => useToastState.getState().current,
};

/** Đặt một lần ở layout gốc. */
export function ToastHost() {
  const styles = useStyles();
  const current = useToastState((s) => s.current);
  const insets = useSafeAreaInsets();
  useEffect(() => {
    if (!current) {
      return;
    }
    const timer = setTimeout(() => toast.hide(current.id), DURATION_MS);
    return () => clearTimeout(timer);
  }, [current]);
  if (!current) {
    return null;
  }
  return (
    <Pressable
      testID="toast"
      accessibilityRole="alert"
      accessibilityLiveRegion="assertive"
      onPress={() => toast.hide(current.id)}
      style={[
        styles.toast,
        { bottom: insets.bottom + sizes.tabBar + spacing.md },
        current.tone === 'error' ? styles.error : styles.info,
      ]}
    >
      <Text style={styles.text}>{current.message}</Text>
    </Pressable>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    toast: {
      position: 'absolute',
      left: spacing.screen,
      right: spacing.screen,
      borderRadius: radius.input,
      paddingVertical: spacing.md + spacing.xxs,
      paddingHorizontal: spacing.lg,
    },
    info: { backgroundColor: colors.ink },
    error: { backgroundColor: colors.danger },
    text: { fontFamily: fonts.medium, fontSize: fontSizes.md, color: colors.white },
  });
}
