import { useEffect } from 'react';
import { ActivityIndicator, View } from 'react-native';
import { router } from 'expo-router';
import { useTheme } from '@/hooks/useTheme';
import { openRunEntry } from '../hooks';

/**
 * Tab "Chạy" mở thẳng bằng đường dẫn /run (nút giữa thanh tab gọi openRunEntry trực tiếp, xem (tabs)/_layout):
 * GET /runs/current → có buổi thì E5, không (7002) hoặc lỗi mạng thì E1.
 */
export function RunScreen() {
  const { colors } = useTheme();
  useEffect(() => {
    void openRunEntry((path) => router.replace(path as '/run/goal'));
  }, []);
  return (
    <View style={{ flex: 1, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.paper }}>
      <ActivityIndicator color={colors.primary} />
    </View>
  );
}
