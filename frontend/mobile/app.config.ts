import type { ConfigContext, ExpoConfig } from 'expo/config';
import appVersion from './app-version.json';

/**
 * Cấu hình Expo của VataS (chỉ Android, chạy bằng DEVELOPMENT BUILD, không dùng Expo Go).
 * Biến EXPO_PUBLIC_* đọc từ .env (xem .env.example); src/constants/config.ts kiểm tra lại khi app khởi động.
 * Màu nền native lấy theo theme.colors.paper / primary (src/constants/theme.ts).
 */
const FACEBOOK_APP_ID = process.env.EXPO_PUBLIC_FACEBOOK_APP_ID ?? '';
const FACEBOOK_CLIENT_TOKEN = process.env.EXPO_PUBLIC_FACEBOOK_CLIENT_TOKEN ?? '';

if (!FACEBOOK_APP_ID || !FACEBOOK_CLIENT_TOKEN) {
  // Plugin Facebook bắt buộc có appID khi prebuild; thiếu thì dùng giá trị giữ chỗ để vẫn build được bản thử
  console.warn(
    '[app.config] Thiếu EXPO_PUBLIC_FACEBOOK_APP_ID / EXPO_PUBLIC_FACEBOOK_CLIENT_TOKEN: đăng nhập Facebook sẽ không chạy',
  );
}

export default ({ config }: ConfigContext): ExpoConfig => ({
  ...config,
  name: 'VataS',
  slug: 'runai',
  version: appVersion.version,
  orientation: 'portrait',
  icon: './assets/images/icon.png',
  scheme: 'runai',
  userInterfaceStyle: 'automatic',
  platforms: ['android'],
  android: {
    package: 'com.doan2026.runai',
    versionCode: appVersion.androidVersionCode,
    permissions: [
      'ACCESS_COARSE_LOCATION',
      'ACCESS_FINE_LOCATION',
      'CAMERA',
      'INTERNET',
      'POST_NOTIFICATIONS',
      'RECORD_AUDIO',
      'VIBRATE',
    ],
    adaptiveIcon: {
      backgroundColor: '#1F5BC8',
      foregroundImage: './assets/images/android-icon-foreground.png',
      backgroundImage: './assets/images/android-icon-background.png',
      monochromeImage: './assets/images/android-icon-monochrome.png',
    },
    predictiveBackGestureEnabled: false,
  },
  plugins: [
    'expo-router',
    '@maplibre/maplibre-react-native',
    'expo-secure-store',
    [
      'expo-location',
      {
        locationWhenInUsePermission: 'VataS cần vị trí của bạn để gợi ý tuyến chạy gần bạn.',
      },
    ],
    [
      'expo-camera',
      {
        cameraPermission: 'VataS cần dùng camera để quét mã QR trên thiết bị đeo.',
        recordAudioAndroid: false,
      },
    ],
    ['expo-notifications', { color: '#1F4FD1' }],
    'expo-font',
    [
      'expo-splash-screen',
      {
        backgroundColor: '#F6F5F1',
        image: './assets/images/splash-icon.png',
        imageWidth: 150,
      },
    ],
    'expo-audio',
    './scripts/withCmakeVersion',
    '@react-native-google-signin/google-signin',
    [
      'react-native-fbsdk-next',
      {
        appID: FACEBOOK_APP_ID || '000000000000000',
        clientToken: FACEBOOK_CLIENT_TOKEN || 'missing-client-token',
        displayName: 'VataS',
        scheme: `fb${FACEBOOK_APP_ID || '000000000000000'}`,
        isAutoInitEnabled: false,
        autoLogAppEventsEnabled: false,
        advertiserIDCollectionEnabled: false,
      },
    ],
  ],
  experiments: {
    typedRoutes: true,
    reactCompiler: true,
  },
  extra: {
    eas: process.env.EAS_PROJECT_ID ? { projectId: process.env.EAS_PROJECT_ID } : undefined,
  },
});
