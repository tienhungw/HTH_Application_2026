import { Platform } from 'react-native';
import Constants from 'expo-constants';
import * as Device from 'expo-device';
import {
  AndroidImportance,
  getExpoPushTokenAsync,
  getPermissionsAsync,
  requestPermissionsAsync,
  setNotificationChannelAsync,
  setNotificationHandler,
} from 'expo-notifications';
import { api } from './api-client';

/**
 * Thông báo đẩy (APP_SPEC 1.3):
 * - setupPushChannels(): kênh Android "default" và "health-alert" (ưu tiên cao nhất, rung mạnh, âm cảnh báo); app ở
 *   foreground thì KHÔNG hiện thông báo hệ thống (realtime /ws/social đã hiện banner trong app).
 * - registerPushToken(): xin quyền, lấy Expo push token, POST /notifications/push-tokens {token, platform, deviceName}.
 * - unregisterPushToken(): DELETE /notifications/push-tokens {token} trước khi đăng xuất.
 * Mọi lỗi (không có quyền, máy ảo, thiếu EAS projectId, mạng) đều bỏ qua: KHÔNG chặn luồng chính.
 */
export const PUSH_TOKENS_PATH = '/api/v1/notifications/push-tokens';
export const CHANNEL_DEFAULT = 'default';
export const CHANNEL_HEALTH_ALERT = 'health-alert';

let registeredToken: string | null = null;

export async function setupPushChannels(): Promise<void> {
  setNotificationHandler({
    handleNotification: async () => ({
      shouldShowBanner: false,
      shouldShowList: false,
      shouldPlaySound: false,
      shouldSetBadge: false,
    }),
  });
  if (Platform.OS !== 'android') {
    return;
  }
  try {
    await setNotificationChannelAsync(CHANNEL_DEFAULT, { name: 'VataS', importance: AndroidImportance.HIGH });
    await setNotificationChannelAsync(CHANNEL_HEALTH_ALERT, {
      name: 'Cảnh báo sức khỏe',
      importance: AndroidImportance.MAX,
      enableVibrate: true,
      vibrationPattern: [0, 600, 300, 600, 300, 600],
      bypassDnd: true,
    });
  } catch {
    // không tạo được kênh: dùng kênh mặc định của hệ thống
  }
}

export async function registerPushToken(): Promise<boolean> {
  try {
    if (Platform.OS !== 'android' || !Device.isDevice) {
      return false;
    }
    await setupPushChannels();
    let { granted } = await getPermissionsAsync();
    if (!granted) {
      ({ granted } = await requestPermissionsAsync());
    }
    if (!granted) {
      return false;
    }
    const projectId = (Constants.expoConfig?.extra as { eas?: { projectId?: string } } | undefined)?.eas?.projectId;
    const { data: token } = await getExpoPushTokenAsync(projectId ? { projectId } : undefined);
    await api.post<void>(PUSH_TOKENS_PATH, {
      token,
      platform: 'ANDROID',
      deviceName: (Device.modelName ?? 'Android').slice(0, 100),
    });
    registeredToken = token;
    return true;
  } catch {
    return false;
  }
}

/** Đăng xuất: hủy token của máy này để không nhận push của tài khoản cũ (lỗi thì bỏ qua). */
export async function unregisterPushToken(): Promise<void> {
  const token = registeredToken;
  registeredToken = null;
  if (!token) {
    return;
  }
  try {
    await api.delete<void>(PUSH_TOKENS_PATH, { data: { token } });
  } catch {
    // token cũ server sẽ tự bỏ khi Expo báo không còn hợp lệ
  }
}
