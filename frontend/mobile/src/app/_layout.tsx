import { useEffect } from 'react';
import { Stack, router, useSegments, type Href } from 'expo-router';
import { hideAsync, preventAutoHideAsync } from 'expo-splash-screen';
import { StatusBar } from 'expo-status-bar';
import { useFonts } from 'expo-font';
import { QueryClientProvider } from '@tanstack/react-query';
import { I18nextProvider, useTranslation } from 'react-i18next';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import {
  BeVietnamPro_400Regular,
  BeVietnamPro_500Medium,
  BeVietnamPro_600SemiBold,
  BeVietnamPro_700Bold,
} from '@expo-google-fonts/be-vietnam-pro';
import { BarlowCondensed_600SemiBold, BarlowCondensed_700Bold } from '@expo-google-fonts/barlow-condensed';
import { AppErrorBoundary, Dialog, OfflineBanner, ToastHost } from '@/components/ui';
import { useTheme } from '@/hooks/useTheme';
import {
  BootErrorScreen,
  ONBOARDING_ROUTES,
  needsPhone,
  resolveSessionRedirect,
  useSessionBootstrap,
} from '@/features/auth';
import { SocialSocketProvider } from '@/features/notifications';
import { ChatRealtime } from '@/features/social';
import i18n from '@/lib/i18n';
import { queryClient } from '@/lib/query-client';
import { useSession } from '@/stores/session';

// Giữ màn chờ tới khi font sẵn sàng và biết trạng thái phiên
void preventAutoHideAsync();

export default function RootLayout() {
  const [fontsLoaded, fontError] = useFonts({
    BeVietnamPro_400Regular,
    BeVietnamPro_500Medium,
    BeVietnamPro_600SemiBold,
    BeVietnamPro_700Bold,
    BarlowCondensed_600SemiBold,
    BarlowCondensed_700Bold,
  });
  const status = useSession((s) => s.status);
  const { colors, isDark } = useTheme();
  const { bootError, retry } = useSessionBootstrap();
  const fontsReady = fontsLoaded || fontError !== null;
  const ready = fontsReady && (status !== 'loading' || bootError);

  useEffect(() => {
    if (ready) {
      void hideAsync();
    }
  }, [ready]);

  if (!ready) {
    return null;
  }
  return (
    <I18nextProvider i18n={i18n}>
      <QueryClientProvider client={queryClient}>
        <SafeAreaProvider>
          <StatusBar style={isDark ? 'light' : 'dark'} />
          {bootError && status === 'loading' ? (
            <BootErrorScreen onRetry={retry} />
          ) : (
            <SocialSocketProvider>
              <SessionGate />
              <AppErrorBoundary>
                <Stack screenOptions={{ headerShown: false, contentStyle: { backgroundColor: colors.paper } }} />
              </AppErrorBoundary>
              <SessionNotice />
              <ChatRealtime />
            </SocialSocketProvider>
          )}
          <ToastHost />
          <OfflineBanner />
        </SafeAreaProvider>
      </QueryClientProvider>
    </I18nextProvider>
  );
}

/**
 * Gác điều hướng theo phiên (resolveSessionRedirect trong features/auth): welcome / B0 số điện thoại / B1 / (tabs).
 * API trả 403 + 3003 (chưa onboarding) → store tăng onboardingResets → quay về B1, không báo lỗi đỏ.
 */
function SessionGate() {
  const segments = useSegments() as string[];
  const status = useSession((s) => s.status);
  const account = useSession((s) => s.account);
  const onboardingResets = useSession((s) => s.onboardingResets);

  useEffect(() => {
    if (segments[0] === 'dev-ui' && __DEV__) {
      return;
    }
    const target = resolveSessionRedirect({ status, account, segments });
    if (target) {
      router.replace(target as Href);
    }
  }, [status, account, segments]);

  useEffect(() => {
    if (onboardingResets > 0 && !needsPhone(useSession.getState().account)) {
      router.replace(ONBOARDING_ROUTES.personal);
    }
  }, [onboardingResets]);
  return null;
}

/** "Tài khoản của bạn vừa đăng nhập trên thiết bị khác" (401 + 2023): bấm Đăng nhập lại thì về màn đăng nhập. */
function SessionNotice() {
  const { t } = useTranslation();
  const notice = useSession((s) => s.notice);
  const clearNotice = useSession((s) => s.clearNotice);
  return (
    <Dialog
      visible={notice === 'replaced'}
      title={t('session.replacedTitle')}
      message={t('session.replacedMessage')}
      confirmLabel={t('session.backToLogin')}
      onConfirm={() => {
        clearNotice();
        router.replace('/(auth)/login');
      }}
      testID="session-replaced-dialog"
    />
  );
}
