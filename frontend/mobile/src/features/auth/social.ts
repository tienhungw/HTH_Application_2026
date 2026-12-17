import {
  GoogleSignin,
  isCancelledResponse,
  isErrorWithCode,
  statusCodes,
} from '@react-native-google-signin/google-signin';
import { AccessToken, LoginManager, Settings } from 'react-native-fbsdk-next';
import { config } from '@/constants/config';
import i18n from '@/lib/i18n';
import { isApiError } from '@/lib/errors';
import type { SocialProvider } from './types';

/**
 * Lấy token của nhà cung cấp để gửi POST /auth/social:
 * - Google: idToken (GoogleSignin.configure với webClientId = EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID).
 * - Facebook: access token (LoginManager → AccessToken).
 * Người dùng tự hủy → trả null (màn im lặng, không báo lỗi).
 */
let googleConfigured = false;
let facebookInitialized = false;

async function googleToken(): Promise<string | null> {
  if (!googleConfigured) {
    GoogleSignin.configure({ webClientId: config.googleWebClientId });
    googleConfigured = true;
  }
  try {
    await GoogleSignin.hasPlayServices({ showPlayServicesUpdateDialog: true });
    const response = await GoogleSignin.signIn();
    if (isCancelledResponse(response)) {
      return null;
    }
    return response.data.idToken ?? null;
  } catch (e) {
    if (isErrorWithCode(e) && (e.code === statusCodes.SIGN_IN_CANCELLED || e.code === statusCodes.IN_PROGRESS)) {
      return null;
    }
    throw e;
  }
}

async function facebookToken(): Promise<string | null> {
  if (!facebookInitialized) {
    Settings.setAppID(config.facebookAppId);
    Settings.initializeSDK();
    facebookInitialized = true;
  }
  const result = await LoginManager.logInWithPermissions(['public_profile', 'email']);
  if (result.isCancelled) {
    return null;
  }
  const token = await AccessToken.getCurrentAccessToken();
  return token?.accessToken ?? null;
}

export function getSocialToken(provider: SocialProvider): Promise<string | null> {
  return provider === 'GOOGLE' ? googleToken() : facebookToken();
}

/** Đăng xuất khỏi SDK để lần sau người dùng được chọn lại tài khoản. Lỗi bỏ qua. */
export async function signOutSocial(): Promise<void> {
  await Promise.allSettled([
    googleConfigured ? GoogleSignin.signOut() : Promise.resolve(),
    Promise.resolve(LoginManager.logOut()),
  ]);
}

/**
 * Thông báo cho lỗi phát sinh trong SDK Google / Facebook (trước khi gọi backend). Lỗi API trả null để màn dùng
 * getErrorMessage như cũ. Kèm mã lỗi SDK để chẩn đoán cấu hình: Google "10" (DEVELOPER_ERROR) = SHA-1/package của
 * bản build chưa khai báo trong OAuth client Android, hoặc webClientId không cùng project.
 */
export function socialErrorMessage(provider: SocialProvider, e: unknown): string | null {
  if (isApiError(e)) {
    return null;
  }
  if (__DEV__) {
    console.warn(`[social] ${provider} SDK error`, e);
  }
  const name = provider === 'GOOGLE' ? 'Google' : 'Facebook';
  if (isErrorWithCode(e)) {
    if (e.code === statusCodes.PLAY_SERVICES_NOT_AVAILABLE) {
      return i18n.t('auth.social.playServices');
    }
    return i18n.t('auth.social.failed', { provider: name, code: e.code });
  }
  return i18n.t('auth.social.failed', { provider: name, code: e instanceof Error ? e.message : 'unknown' });
}
