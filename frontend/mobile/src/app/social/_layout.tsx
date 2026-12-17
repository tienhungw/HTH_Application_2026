import { Stack } from 'expo-router';
import { colors } from '@/constants/theme';

/** Nhóm bạn bè / chat / lịch hẹn: không header mặc định; F5 Mời chạy mở dạng modal. */
export default function SocialLayout() {
  return (
    <Stack screenOptions={{ headerShown: false, contentStyle: { backgroundColor: colors.paper } }}>
      <Stack.Screen name="invite/[userId]" options={{ presentation: 'modal' }} />
    </Stack>
  );
}
