/**
 * Hàm hình học thuần cho bản đồ (không phụ thuộc MapLibre).
 * - Position: [kinh độ, vĩ độ] như GeoJSON của backend (đưa thẳng vào nguồn GeoJSON, KHÔNG đảo).
 * - LatLng: {lat, lng} như LatLng của route-service.
 * - BBox: [tây, nam, đông, bắc] như LngLatBounds của MapLibre.
 */
export type Position = [lng: number, lat: number];
export type LatLng = { lat: number; lng: number };
export type BBox = [west: number, south: number, east: number, north: number];
export type Padding = { top: number; right: number; bottom: number; left: number };

export const toLatLng = ([lng, lat]: readonly number[]): LatLng => ({ lat: lat ?? 0, lng: lng ?? 0 });
export const toPosition = ({ lat, lng }: LatLng): Position => [lng, lat];

/** Khung bao các điểm. Một điểm → khung suy biến (tây = đông, nam = bắc). Không có điểm → null. */
export function bboxOf(coords: readonly (readonly number[])[]): BBox | null {
  if (coords.length === 0) {
    return null;
  }
  let west = Infinity;
  let south = Infinity;
  let east = -Infinity;
  let north = -Infinity;
  for (const [lng = 0, lat = 0] of coords) {
    west = Math.min(west, lng);
    east = Math.max(east, lng);
    south = Math.min(south, lat);
    north = Math.max(north, lat);
  }
  return [west, south, east, north];
}

export function mergeBbox(boxes: readonly (BBox | null)[]): BBox | null {
  const valid = boxes.filter((b): b is BBox => b !== null);
  if (valid.length === 0) {
    return null;
  }
  return valid.reduce<BBox>(
    (a, b) => [Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.max(a[2], b[2]), Math.max(a[3], b[3])],
    valid[0] as BBox,
  );
}

/** Mở rộng khung thêm `deg` độ mỗi phía. */
export const expandBbox = ([w, s, e, n]: BBox, deg: number): BBox => [w - deg, s - deg, e + deg, n + deg];

export const bboxContainsPoint = ([w, s, e, n]: BBox, { lat, lng }: LatLng): boolean =>
  lng >= w && lng <= e && lat >= s && lat <= n;

/** Khung `inner` nằm trọn trong `outer`. */
export const bboxContainsBbox = (outer: BBox, inner: BBox): boolean =>
  inner[0] >= outer[0] && inner[1] >= outer[1] && inner[2] <= outer[2] && inner[3] <= outer[3];

/** Lề khi fit camera: chừa chỗ cho nút nổi và attribution ở dưới. */
export function fitPadding(extra: Partial<Padding> = {}): Padding {
  return { top: 40, right: 40, bottom: 56, left: 40, ...extra };
}

const EARTH_RADIUS_M = 6_371_008.8;
const rad = (deg: number) => (deg * Math.PI) / 180;

/** Khoảng cách mặt cầu (mét). */
export function haversine(a: LatLng, b: LatLng): number {
  const dLat = rad(b.lat - a.lat);
  const dLng = rad(b.lng - a.lng);
  const h = Math.sin(dLat / 2) ** 2 + Math.cos(rad(a.lat)) * Math.cos(rad(b.lat)) * Math.sin(dLng / 2) ** 2;
  return 2 * EARTH_RADIUS_M * Math.asin(Math.min(1, Math.sqrt(h)));
}

/**
 * Giải mã polyline kiểu Google (Encoded Polyline Algorithm Format), độ chính xác 1e-5 mặc định.
 * Dùng cho tin chia sẻ buổi chạy (giai đoạn 7).
 */
export function decodePolyline(encoded: string, precision = 5): LatLng[] {
  const factor = 10 ** precision;
  const points: LatLng[] = [];
  let index = 0;
  let lat = 0;
  let lng = 0;
  const next = (): number => {
    let result = 0;
    let shift = 0;
    let byte: number;
    do {
      byte = encoded.charCodeAt(index++) - 63;
      result |= (byte & 0x1f) << shift;
      shift += 5;
    } while (byte >= 0x20);
    return result & 1 ? ~(result >> 1) : result >> 1;
  };
  while (index < encoded.length) {
    lat += next();
    lng += next();
    points.push({ lat: lat / factor, lng: lng / factor });
  }
  return points;
}

/** Mã hoá polyline kiểu Google (ngược với decodePolyline). Dùng gửi tuyến kèm lời mời chạy. */
export function encodePolyline(points: readonly LatLng[], precision = 5): string {
  const factor = 10 ** precision;
  let out = '';
  let prevLat = 0;
  let prevLng = 0;
  const put = (delta: number) => {
    let v = delta < 0 ? ~(delta << 1) : delta << 1;
    while (v >= 0x20) {
      out += String.fromCharCode((0x20 | (v & 0x1f)) + 63);
      v >>= 5;
    }
    out += String.fromCharCode(v + 63);
  };
  for (const p of points) {
    const lat = Math.round(p.lat * factor);
    const lng = Math.round(p.lng * factor);
    put(lat - prevLat);
    put(lng - prevLng);
    prevLat = lat;
    prevLng = lng;
  }
  return out;
}
