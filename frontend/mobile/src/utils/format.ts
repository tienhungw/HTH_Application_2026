import dayjs, { APP_TIMEZONE, dateFormat } from '@/lib/dayjs';

/**
 * Định dạng số theo locale đang chọn. Giờ server là UTC (ISO-8601), hiển thị theo Asia/Ho_Chi_Minh.
 */
const EMPTY = '--';

const isNumber = (v: number | null | undefined): v is number => typeof v === 'number' && Number.isFinite(v);

/** 8420 → "8.420"; 5.126 (decimals 2) → "5,13". */
export function formatNumber(value: number | null | undefined, decimals = 0): string {
  if (!isNumber(value)) {
    return EMPTY;
  }
  const roundedValue = Number(value.toFixed(decimals));
  const rounded = roundedValue === 0 ? 0 : roundedValue;
  return new Intl.NumberFormat(dayjs.locale(), {
    minimumFractionDigits: decimals,
    maximumFractionDigits: decimals,
  }).format(rounded);
}

/** Mét → "5,12" (km, 2 chữ số thập phân, không đơn vị). */
export function formatDistanceValue(meters: number | null | undefined, decimals = 2): string {
  return isNumber(meters) ? formatNumber(meters / 1000, decimals) : EMPTY;
}

/** Mét → "5,12 km". */
export function formatDistance(meters: number | null | undefined, decimals = 2): string {
  return isNumber(meters) ? `${formatDistanceValue(meters, decimals)} km` : EMPTY;
}

/** Nhịp độ giây/km → "6:11" (phút:giây, đơn vị phút/km do nơi gọi thêm; null, 0 → "--"). */
export function formatPace(secondsPerKm: number | null | undefined): string {
  if (!isNumber(secondsPerKm) || secondsPerKm <= 0) {
    return EMPTY;
  }
  const total = Math.round(secondsPerKm);
  const minutes = Math.floor(total / 60);
  const seconds = total % 60;
  return `${minutes}:${String(seconds).padStart(2, '0')}`;
}

/** Giây → "31:42" (dưới 1 giờ) hoặc "1:05:10". */
export function formatDuration(totalSeconds: number | null | undefined): string {
  if (!isNumber(totalSeconds) || totalSeconds < 0) {
    return EMPTY;
  }
  const s = Math.floor(totalSeconds);
  const hours = Math.floor(s / 3600);
  const minutes = Math.floor((s % 3600) / 60);
  const seconds = s % 60;
  const ss = String(seconds).padStart(2, '0');
  return hours > 0 ? `${hours}:${String(minutes).padStart(2, '0')}:${ss}` : `${String(minutes).padStart(2, '0')}:${ss}`;
}

/** ISO-8601 UTC → ngày theo ngôn ngữ đang chọn, theo múi giờ Việt Nam. */
export function formatDate(iso: string | null | undefined): string {
  if (!iso) {
    return EMPTY;
  }
  const d = dayjs.utc(iso);
  return d.isValid() ? d.tz(APP_TIMEZONE).format(dateFormat()) : EMPTY;
}

/** ISO-8601 UTC → "HH:mm" giờ Việt Nam. */
export function formatTime(iso: string | null | undefined): string {
  if (!iso) {
    return EMPTY;
  }
  const d = dayjs.utc(iso);
  return d.isValid() ? d.tz(APP_TIMEZONE).format('HH:mm') : EMPTY;
}
