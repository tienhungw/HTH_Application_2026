import i18n from 'i18next';
import { initReactI18next } from 'react-i18next';
import vi from '@/constants/locales/vi.json';
import en from '@/constants/locales/en.json';
import './dayjs';

/**
 * i18n: mọi chữ giao diện đi qua t('...'), tiếng Việt trước (en có thể còn trống → rơi về vi).
 * Ngôn ngữ đang chọn quyết định header Accept-Language của api-client (stores/settings đổi bằng changeLanguage).
 */
export const LANGUAGES = ['vi', 'en'] as const;
export type Language = (typeof LANGUAGES)[number];

void i18n.use(initReactI18next).init({
  resources: { vi: { translation: vi }, en: { translation: en } },
  lng: 'vi',
  fallbackLng: 'vi',
  interpolation: { escapeValue: false },
  returnNull: false,
});

export const currentLanguage = (): Language => (i18n.language === 'en' ? 'en' : 'vi');

export default i18n;
