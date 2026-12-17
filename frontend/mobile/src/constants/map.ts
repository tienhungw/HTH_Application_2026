/**
 * Khung bản đồ theo vùng dữ liệu đồ thị route-service đang nạp.
 * route-service (app/graph/graph_store.py) lấy store.bounds = min/max vĩ độ, kinh độ của road_network.nodes và chỉ nhận
 * điểm xuất phát nằm trong khung đó cộng lề coverage_margin_deg = 0.005 (app/core/config.py), ngoài khung → 8001.
 * Giá trị dưới đây đọc từ route_db ngày 23/11/2026 (65 292 nút, phía tây Hà Nội: Hà Đông, Nam/Bắc Từ Liêm, Cầu Giấy...).
 * Nạp lại đồ thị vùng khác thì cập nhật bằng:
 *   SELECT min(latitude), max(latitude), min(longitude), max(longitude) FROM road_network.nodes;
 */
export const ROUTE_COVERAGE = {
  south: 20.9125291,
  north: 21.0464573,
  west: 105.6721362,
  east: 105.824722,
} as const;

/** Lề route-service chấp nhận ngoài khung (coverage_margin_deg). */
export const COVERAGE_MARGIN_DEG = 0.005;

/** Khung kéo bản đồ (maxBounds, [tây, nam, đông, bắc]): rộng hơn vùng dữ liệu một chút để còn thấy xung quanh. */
const MAX_BOUNDS_PAD_DEG = 0.06;
export const MAP_MAX_BOUNDS: [number, number, number, number] = [
  ROUTE_COVERAGE.west - MAX_BOUNDS_PAD_DEG,
  ROUTE_COVERAGE.south - MAX_BOUNDS_PAD_DEG,
  ROUTE_COVERAGE.east + MAX_BOUNDS_PAD_DEG,
  ROUTE_COVERAGE.north + MAX_BOUNDS_PAD_DEG,
];

/** Tâm vùng dữ liệu: dùng khi chưa có vị trí người dùng. */
export const MAP_DEFAULT_CENTER = {
  lat: (ROUTE_COVERAGE.south + ROUTE_COVERAGE.north) / 2,
  lng: (ROUTE_COVERAGE.west + ROUTE_COVERAGE.east) / 2,
} as const;

export const MAP_MIN_ZOOM = 10;
export const MAP_DEFAULT_ZOOM = 14;
export const MAP_POINT_ZOOM = 15;

/** Style Stadia bản tối (chủ đề tối): đổi alidade_smooth → alidade_smooth_dark trong URL. */
export const darkStyleUrl = (url: string): string =>
  url.includes('alidade_smooth_dark') ? url : url.replace('alidade_smooth', 'alidade_smooth_dark');
