import { router, Tabs, usePathname, type Href } from 'expo-router';
import { TabBar, type TabKey } from '@/components/ui';
import { openRunEntry } from '@/features/run';

type TabBarArgs = Parameters<NonNullable<React.ComponentProps<typeof Tabs>['tabBar']>>[0];

/**
 * 5 nút: Trang chủ (index), Bạn bè (friends), Chạy (nút giữa → E5 nếu đang chạy, không thì E1; luồng E ngoài nhóm tabs), CLB (clubs), Cá nhân
 * (profile).
 * leaderboard giữ file nhưng ẩn khỏi thanh tab (href: null), mở từ CLB và sự kiện.
 */
export default function TabsLayout() {
  return (
    <Tabs screenOptions={{ headerShown: false }} tabBar={(props) => <AppTabBar {...props} />}>
      <Tabs.Screen name="index" />
      <Tabs.Screen name="friends" />
      <Tabs.Screen name="run" />
      <Tabs.Screen name="clubs" />
      <Tabs.Screen name="profile" />
      <Tabs.Screen name="leaderboard" options={{ href: null }} />
    </Tabs>
  );
}

function AppTabBar({ state, navigateToTab, insets }: TabBarArgs) {
  const pathname = usePathname();
  const go = (name: string) => {
    const route = state.routes.find((r) => r.name === name);
    if (!route) {
      return;
    }
    // Bấm lại tab đang mở mà đang ở màn con (CLB → trang CLB / sự kiện) thì về màn gốc của tab, như thanh tab mặc định.
    // Trang chủ mở thẳng chi tiết sự kiện trong ngăn xếp CLB nên ngăn xếp có thể chỉ có màn đó:
    // dismissTo quay về màn gốc nếu có, không thì thay màn hiện tại bằng màn gốc.
    const focused = state.routes[state.index]?.key === route.key;
    const root = `/${name}`;
    if (focused && name !== 'index' && pathname.startsWith(`${root}/`)) {
      router.dismissTo(`/(tabs)/${name}` as Href);
      return;
    }
    navigateToTab(route.key);
  };
  return (
    <TabBar
      active={state.routes[state.index]?.name ?? 'index'}
      bottomInset={insets.bottom}
      onTabPress={(key: TabKey) => go(key)}
      // GET /runs/current: có buổi → E5 (/run/live); 7002 hoặc lỗi mạng → E1 (/run/goal)
      onRunPress={() => void openRunEntry()}
    />
  );
}
