import { Stack } from 'expo-router';
import { colors } from '@/constants/theme';
import { OnboardingHeader } from '@/features/onboarding';

/** Luồng hoàn thiện thông tin B0–B4: header chung "Bước x/4"; back hệ thống về bước trước. */
export default function OnboardingLayout() {
  return (
    <Stack
      screenOptions={{
        header: ({ route }) => <OnboardingHeader routeName={route.name} />,
        contentStyle: { backgroundColor: colors.paper },
      }}
    />
  );
}
