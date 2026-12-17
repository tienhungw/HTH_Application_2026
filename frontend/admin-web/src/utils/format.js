// Định dạng số, khoảng cách, thời gian theo vi-VN và giờ Việt Nam.
const nf = new Intl.NumberFormat('vi-VN');
const isNil = (v) => v === null || v === undefined || Number.isNaN(v);

export const num = (v) => (isNil(v) ? '—' : nf.format(v));
export const dec = (v, d = 1) =>
  isNil(v) ? '—' : new Intl.NumberFormat('vi-VN', { minimumFractionDigits: d, maximumFractionDigits: d }).format(v);
export const compact = (v) =>
  isNil(v) ? '—' : new Intl.NumberFormat('vi-VN', { notation: 'compact', maximumFractionDigits: 1 }).format(v);
export const km = (meters, d = 1) => (isNil(meters) ? '—' : `${dec(meters / 1000, d)} km`);
export const pct = (v, d = 1) => (isNil(v) ? '—' : `${dec(v, d)}%`);
export const share = (part, total, d = 1) => (total ? pct((part / total) * 100, d) : '—');

const TZ = 'Asia/Ho_Chi_Minh';
const dtf = new Intl.DateTimeFormat('vi-VN', { timeZone: TZ, day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit' });
const df = new Intl.DateTimeFormat('vi-VN', { timeZone: TZ, day: '2-digit', month: '2-digit', year: 'numeric' });
const tf = new Intl.DateTimeFormat('vi-VN', { timeZone: TZ, hour: '2-digit', minute: '2-digit', second: '2-digit' });

export const dateTime = (iso) => (iso ? dtf.format(new Date(iso)) : '—');
export const date = (iso) => (iso ? df.format(new Date(iso)) : '—');
export const time = (iso) => (iso ? tf.format(new Date(iso)) : '—');

export function ago(iso, now = Date.now()) {
  if (!iso) return '—';
  const sec = Math.round((now - new Date(iso).getTime()) / 1000);
  if (sec < 60) return 'vừa xong';
  if (sec < 3600) return `${Math.floor(sec / 60)} phút trước`;
  if (sec < 86400) return `${Math.floor(sec / 3600)} giờ trước`;
  if (sec < 86400 * 30) return `${Math.floor(sec / 86400)} ngày trước`;
  return date(iso);
}

/** "2026-11" → "T11/26" (trục biểu đồ); "2026-11-05" → "5/11". */
export const monthLabel = (ym) => {
  const [y, m] = String(ym).split('-');
  return `T${Number(m)}/${String(y).slice(2)}`;
};
export const dayLabel = (ymd) => {
  const [, m, d] = String(ymd).split('-');
  return `${Number(d)}/${Number(m)}`;
};
/** "2026-11-05" → "05/11/2026"; "2026-11" → "11/2026". */
export const vnDate = (s) => String(s).split('-').reverse().join('/');

export const duration = (sec) => {
  if (isNil(sec)) return '—';
  const h = Math.floor(sec / 3600);
  const m = Math.floor((sec % 3600) / 60);
  const s = sec % 60;
  return h ? `${h} giờ ${m} phút` : `${m} phút ${s} giây`;
};

export const sum = (list, pick = (x) => x) => (list ?? []).reduce((a, x) => a + (pick(x) || 0), 0);

const ymf = new Intl.DateTimeFormat('en-CA', { timeZone: TZ, year: 'numeric', month: '2-digit' });
/** Tháng theo giờ Việt Nam của một thời điểm: "2026-11". */
export const monthKey = (iso) => (iso ? ymf.format(new Date(iso)).slice(0, 7) : null);
/** n tháng gần nhất (cũ → mới) dạng "YYYY-MM", tính theo giờ Việt Nam. */
export function lastMonths(n, now = new Date()) {
  const [y, m] = monthKey(now.toISOString()).split('-').map(Number);
  return Array.from({ length: n }, (_, i) => {
    const d = new Date(Date.UTC(y, m - 1 - (n - 1 - i), 1));
    return `${d.getUTCFullYear()}-${String(d.getUTCMonth() + 1).padStart(2, '0')}`;
  });
}
