import { formatNumber } from '@/utils/format';
import type { ComponentScore, WeatherSnapshot } from './types';

/**
 * "Vì sao tuyến này" (D12): 7 tiêu chí Fuzzy của bộ xếp hạng route-service (app/ml/ranker_input.py CRITERION_KEYS).
 * Server chỉ gửi tiêu chí có trọng số > 0 và có dữ liệu (vd fewTurns chỉ khi người dùng muốn ít rẽ).
 * Key lạ (backend thêm sau) → bỏ qua, không crash.
 */
export const SCORE_COMPONENTS = [
  'distanceMatch',
  'fewTurns',
  'fewIntersections',
  'fewMajorRoads',
  'dedicatedPaths',
  'greenBlue',
  'roundShape',
] as const;
export type ScoreComponent = (typeof SCORE_COMPONENTS)[number];

export type ScoreBar = { key: ScoreComponent; label: string; score: number; weight: number };

const isKnown = (key: string): key is ScoreComponent => (SCORE_COMPONENTS as readonly string[]).includes(key);
const clamp01 = (v: number) => Math.min(1, Math.max(0, Number.isFinite(v) ? v : 0));

/** Thanh điểm sắp theo weight giảm dần (cùng weight thì theo thứ tự của backend); score kẹp 0–1. */
export function translateScoreBreakdown(
  breakdown: Record<string, ComponentScore> | null | undefined,
  label: (key: ScoreComponent) => string,
): ScoreBar[] {
  return Object.entries(breakdown ?? {})
    .filter((entry): entry is [ScoreComponent, ComponentScore] => isKnown(entry[0]))
    .map(([key, c]) => ({ key, label: label(key), score: clamp01(c.score), weight: c.weight ?? 0 }))
    .sort((a, b) => b.weight - a.weight || SCORE_COMPONENTS.indexOf(a.key) - SCORE_COMPONENTS.indexOf(b.key));
}

// ---------- Thời tiết ----------

/** AQI thang 1–5 của OpenWeatherMap; ≥ 4 tô cam. */
export const AQI_WARN = 4;

export type WeatherSummary = {
  temperature: string | null;
  description: string | null;
  aqi: number | null;
  aqiWarn: boolean;
  /** Mưa 1 giờ qua (mm) đã định dạng, null nếu không mưa. */
  rain: string | null;
  isDark: boolean;
};

/** source = UNAVAILABLE (hoặc không có dữ liệu) → null: ẩn thẻ thời tiết. */
export function weatherSummary(w: WeatherSnapshot | null | undefined): WeatherSummary | null {
  if (!w || w.source === 'UNAVAILABLE') {
    return null;
  }
  const aqi = typeof w.aqi === 'number' && w.aqi >= 1 && w.aqi <= 5 ? w.aqi : null;
  return {
    temperature: typeof w.temperatureC === 'number' ? `${Math.round(w.temperatureC)}°C` : null,
    description: w.description ?? null,
    aqi,
    aqiWarn: aqi !== null && aqi >= AQI_WARN,
    rain: typeof w.rain1hMm === 'number' && w.rain1hMm > 0 ? formatNumber(w.rain1hMm, 1) : null,
    isDark: w.isDark === true,
  };
}
