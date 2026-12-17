/** Thang chia "đẹp" từ 0: đỉnh làm tròn, khoảng 4 vạch (1 / 2 / 2,5 / 5 × 10^n). */
export function niceScale(max, count = 4) {
  if (!max || max <= 0) return { top: 1, ticks: [0, 1] };
  const raw = max / count;
  const mag = 10 ** Math.floor(Math.log10(raw));
  const step = [1, 2, 2.5, 5, 10].map((m) => m * mag).find((s) => s >= raw) ?? 10 * mag;
  const top = Math.ceil(max / step - 1e-9) * step;
  const ticks = [];
  for (let i = 0; i * step <= top + step / 2; i += 1) ticks.push(Number((i * step).toFixed(6)));
  return { top, ticks };
}

/** Nhãn trục: đủ số dưới 10.000, rút gọn từ 10.000 (10 N, 1,2 Tr). */
export const axisLabel = (v) =>
  Math.abs(v) >= 10000
    ? new Intl.NumberFormat('vi-VN', { notation: 'compact', maximumFractionDigits: 1 }).format(v)
    : new Intl.NumberFormat('vi-VN').format(v);

/** Cách mấy nhãn mới in một nhãn trục x để không chồng chữ (~46px mỗi nhãn). */
export const labelEvery = (count, plotWidth, minGap = 46) => Math.max(1, Math.ceil(count / Math.max(1, Math.floor(plotWidth / minGap))));

/** Cột bo 4px ở đầu dữ liệu, vuông ở gốc. */
export function columnPath(x, y, w, h) {
  if (h <= 0) return '';
  const r = Math.min(4, w / 2, h);
  return `M${x},${y + h}V${y + r}Q${x},${y} ${x + r},${y}H${x + w - r}Q${x + w},${y} ${x + w},${y + r}V${y + h}Z`;
}

/** Cung tròn theo góc (0 = 12 giờ, thuận chiều kim đồng hồ). */
export function arcPath(cx, cy, r, a0, a1) {
  const p = (a) => [cx + r * Math.sin(a), cy - r * Math.cos(a)];
  const [x0, y0] = p(a0);
  const [x1, y1] = p(a1);
  return `M${x0},${y0}A${r},${r} 0 ${a1 - a0 > Math.PI ? 1 : 0} 1 ${x1},${y1}`;
}
