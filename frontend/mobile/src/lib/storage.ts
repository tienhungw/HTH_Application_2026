import * as SecureStore from 'expo-secure-store';

/**
 * Lưu token và cài đặt nhẹ (ngôn ngữ) trong expo-secure-store. Giữ bản trong bộ nhớ để không đọc SecureStore mỗi request.
 * Không ghi token ra log.
 */
const KEYS = {
  accessToken: 'runai.accessToken',
  refreshToken: 'runai.refreshToken',
  language: 'runai.language',
  themeMode: 'runai.themeMode',
  recentSearches: 'runai.recentSearches',
} as const;

export type Tokens = { accessToken: string; refreshToken: string };

let cache: { accessToken: string | null; refreshToken: string | null } = { accessToken: null, refreshToken: null };

export const storage = {
  /** Đọc token từ SecureStore vào bộ nhớ (gọi một lần lúc mở app). */
  async loadTokens(): Promise<Tokens | null> {
    const [accessToken, refreshToken] = await Promise.all([
      SecureStore.getItemAsync(KEYS.accessToken),
      SecureStore.getItemAsync(KEYS.refreshToken),
    ]);
    cache = { accessToken, refreshToken };
    return accessToken && refreshToken ? { accessToken, refreshToken } : null;
  },

  getAccessToken(): string | null {
    return cache.accessToken;
  },

  getRefreshToken(): string | null {
    return cache.refreshToken;
  },

  async setTokens(tokens: Tokens): Promise<void> {
    cache = { ...tokens };
    await Promise.all([
      SecureStore.setItemAsync(KEYS.accessToken, tokens.accessToken),
      SecureStore.setItemAsync(KEYS.refreshToken, tokens.refreshToken),
    ]);
  },

  async clearTokens(): Promise<void> {
    cache = { accessToken: null, refreshToken: null };
    await Promise.all([SecureStore.deleteItemAsync(KEYS.accessToken), SecureStore.deleteItemAsync(KEYS.refreshToken)]);
  },

  async getLanguage(): Promise<string | null> {
    return SecureStore.getItemAsync(KEYS.language);
  },

  async setLanguage(language: string): Promise<void> {
    await SecureStore.setItemAsync(KEYS.language, language);
  },

  async getThemeMode(): Promise<string | null> {
    return SecureStore.getItemAsync(KEYS.themeMode);
  },

  async setThemeMode(mode: string): Promise<void> {
    await SecureStore.setItemAsync(KEYS.themeMode, mode);
  },

  /** C2: tối đa 10 từ khóa tìm gần nhất (mới nhất trước). */
  async getRecentSearches(): Promise<string[]> {
    try {
      const raw = await SecureStore.getItemAsync(KEYS.recentSearches);
      const list: unknown = raw ? JSON.parse(raw) : [];
      return Array.isArray(list) ? list.filter((x): x is string => typeof x === 'string') : [];
    } catch {
      return [];
    }
  },

  async addRecentSearch(keyword: string, max = 10): Promise<string[]> {
    const k = keyword.trim();
    const current = await storage.getRecentSearches();
    const next = [k, ...current.filter((x) => x.toLowerCase() !== k.toLowerCase())].slice(0, max);
    await SecureStore.setItemAsync(KEYS.recentSearches, JSON.stringify(next));
    return next;
  },
};
