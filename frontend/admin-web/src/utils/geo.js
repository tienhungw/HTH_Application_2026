/**
 * Chiếu toạ độ [lng, lat] lên khung W×H (phép chiếu phẳng có hiệu chỉnh cos(lat), đủ chính xác cho quy mô một buổi
 * chạy) để vẽ đường chạy bằng SVG, không cần bản đồ nền.
 */
export function projectTrack(lines, W, H, pad = 14) {
  const all = lines.flat().filter((c) => Array.isArray(c) && c.length >= 2);
  if (all.length < 2) return null;
  const lat0 = all.reduce((a, c) => a + c[1], 0) / all.length;
  const k = Math.cos((lat0 * Math.PI) / 180);
  const xs = all.map((c) => c[0] * k);
  const ys = all.map((c) => c[1]);
  const minX = Math.min(...xs);
  const maxX = Math.max(...xs);
  const minY = Math.min(...ys);
  const maxY = Math.max(...ys);
  const scale = Math.min((W - 2 * pad) / (maxX - minX || 1e-9), (H - 2 * pad) / (maxY - minY || 1e-9));
  const ox = (W - (maxX - minX) * scale) / 2;
  const oy = (H - (maxY - minY) * scale) / 2;
  const point = (c) => [ox + (c[0] * k - minX) * scale, H - (oy + (c[1] - minY) * scale)];
  const path = (coords) =>
    (coords ?? []).map((c, i) => {
      const [x, y] = point(c);
      return `${i ? 'L' : 'M'}${x.toFixed(1)},${y.toFixed(1)}`;
    }).join('');
  return { point, path };
}
