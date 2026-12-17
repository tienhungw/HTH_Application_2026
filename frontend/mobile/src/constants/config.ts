import { z } from 'zod';

/**
 * Biến môi trường EXPO_PUBLIC_* (Expo nhúng vào bundle). Thiếu hoặc sai thì ném lỗi rõ ràng ngay khi khởi động.
 * Expo chỉ thay được process.env.EXPO_PUBLIC_X viết tường minh, nên đọc từng biến.
 */
const url = (name: string, protocols: string[]) =>
  z
    .string({ error: `Thiếu ${name} trong .env (xem .env.example)` })
    .trim()
    .min(1, `Thiếu ${name} trong .env (xem .env.example)`)
    .refine((v) => protocols.some((p) => v.startsWith(`${p}://`)), {
      message: `${name} phải bắt đầu bằng ${protocols.map((p) => `${p}://`).join(' hoặc ')}`,
    })
    .transform((v) => v.replace(/\/+$/, ''));

const required = (name: string) =>
  z
    .string({ error: `Thiếu ${name} trong .env (xem .env.example)` })
    .trim()
    .min(1, `Thiếu ${name} trong .env (xem .env.example)`);

const schema = z.object({
  EXPO_PUBLIC_API_URL: url('EXPO_PUBLIC_API_URL', ['http', 'https']),
  EXPO_PUBLIC_WS_URL: url('EXPO_PUBLIC_WS_URL', ['ws', 'wss']),
  EXPO_PUBLIC_MAP_STYLE_URL: url('EXPO_PUBLIC_MAP_STYLE_URL', ['http', 'https']),
  EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID: required('EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID'),
  EXPO_PUBLIC_FACEBOOK_APP_ID: required('EXPO_PUBLIC_FACEBOOK_APP_ID'),
  EXPO_PUBLIC_FACEBOOK_CLIENT_TOKEN: required('EXPO_PUBLIC_FACEBOOK_CLIENT_TOKEN'),
});

export type AppConfig = {
  apiUrl: string;
  wsUrl: string;
  mapStyleUrl: string;
  googleWebClientId: string;
  facebookAppId: string;
  facebookClientToken: string;
};

export function parseConfig(source: Record<string, string | undefined>): AppConfig {
  const result = schema.safeParse(source);
  if (!result.success) {
    const lines = result.error.issues.map((i) => `- ${i.message}`).join('\n');
    throw new Error(`Cấu hình .env không hợp lệ:\n${lines}`);
  }
  const e = result.data;
  return {
    apiUrl: e.EXPO_PUBLIC_API_URL,
    wsUrl: e.EXPO_PUBLIC_WS_URL,
    mapStyleUrl: e.EXPO_PUBLIC_MAP_STYLE_URL,
    googleWebClientId: e.EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID,
    facebookAppId: e.EXPO_PUBLIC_FACEBOOK_APP_ID,
    facebookClientToken: e.EXPO_PUBLIC_FACEBOOK_CLIENT_TOKEN,
  };
}

export const config: AppConfig = parseConfig({
  EXPO_PUBLIC_API_URL: process.env.EXPO_PUBLIC_API_URL,
  EXPO_PUBLIC_WS_URL: process.env.EXPO_PUBLIC_WS_URL,
  EXPO_PUBLIC_MAP_STYLE_URL: process.env.EXPO_PUBLIC_MAP_STYLE_URL,
  EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID: process.env.EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID,
  EXPO_PUBLIC_FACEBOOK_APP_ID: process.env.EXPO_PUBLIC_FACEBOOK_APP_ID,
  EXPO_PUBLIC_FACEBOOK_CLIENT_TOKEN: process.env.EXPO_PUBLIC_FACEBOOK_CLIENT_TOKEN,
});
