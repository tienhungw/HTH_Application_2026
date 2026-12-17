import { Stack } from 'expo-router';
import { colors } from '@/constants/theme';

/**
 * Luồng buổi chạy E1–E6 nằm ngoài nhóm (tabs): không hiện thanh tab. Không header mặc định.
 * live (E5) và summary (E6): tắt vuốt back; back hệ thống do màn tự xử lý (E5 hỏi trước khi thoát, E6 về Trang chủ).
 */
export default function RunLayout() {
  return (
    <Stack screenOptions={{ headerShown: false, contentStyle: { backgroundColor: colors.paper } }}>
      <Stack.Screen name="live" options={{ gestureEnabled: false }} />
      <Stack.Screen name="summary/[runId]" options={{ gestureEnabled: false }} />
    </Stack>
  );
}
