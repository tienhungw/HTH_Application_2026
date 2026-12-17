import { Stack } from 'expo-router';
import { colors } from '@/constants/theme';

/** Tab CLB là một ngăn xếp: danh sách CLB → trang CLB. */
export default function ClubsLayout() {
  return <Stack screenOptions={{ headerShown: false, contentStyle: { backgroundColor: colors.paper } }} />;
}
