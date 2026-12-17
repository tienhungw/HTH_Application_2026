import { create } from 'zustand';
import i18n, { LANGUAGES, type Language } from '@/lib/i18n';
import { setDayjsLocale } from '@/lib/dayjs';
import { storage } from '@/lib/storage';

/**
 * Cài đặt trên máy: ngôn ngữ (vi | en). Đổi ngôn ngữ thì i18n đổi theo, kéo theo header Accept-Language của api-client.
 * (APP_SPEC D8: ngôn ngữ lưu ở server; đồng bộ với server làm ở giai đoạn Cài đặt.)
 */
type SettingsState = {
  language: Language;
  themeMode: 'light' | 'dark' | 'system';
  hydrate: () => Promise<void>;
  setLanguage: (language: Language) => Promise<void>;
  setThemeMode: (mode: 'light' | 'dark' | 'system') => Promise<void>;
};

export const useSettings = create<SettingsState>((set) => ({
  language: 'vi',
  themeMode: 'system',
  hydrate: async () => {
    const [saved, savedTheme] = await Promise.all([storage.getLanguage(), storage.getThemeMode()]);
    const language = (LANGUAGES as readonly string[]).includes(saved ?? '') ? (saved as Language) : 'vi';
    // dayjs trước i18n: changeLanguage làm các màn dùng useTranslation vẽ lại ngay, số / ngày phải theo locale mới
    setDayjsLocale(language);
    await i18n.changeLanguage(language);
    const themeMode = savedTheme === 'light' || savedTheme === 'dark' ? savedTheme : 'system';
    set({ language, themeMode });
  },
  setLanguage: async (language) => {
    setDayjsLocale(language);
    await i18n.changeLanguage(language);
    await storage.setLanguage(language);
    set({ language });
  },
  setThemeMode: async (themeMode) => {
    await storage.setThemeMode(themeMode);
    set({ themeMode });
  },
}));
