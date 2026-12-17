import { useMemo } from 'react';
import { GeoJSONSource, Layer } from '@maplibre/maplibre-react-native';
import { colors } from '@/constants/theme';
import type { LatLng } from './geo';

/**
 * Vệt đã chạy (E5, E8): nét đậm primaryDark. Điểm lấy từ THIẾT BỊ qua server (không phải GPS điện thoại).
 * Nhận mảng {lat, lng}; ít hơn 2 điểm thì không vẽ.
 */
export type TrackLayerProps = { points: readonly LatLng[] };

const TRACK_WIDTH = 5;

export function TrackLayer({ points }: TrackLayerProps) {
  const data = useMemo<GeoJSON.Feature>(
    () => ({
      type: 'Feature',
      properties: {},
      geometry: { type: 'LineString', coordinates: points.map((p) => [p.lng, p.lat]) },
    }),
    [points],
  );
  if (points.length < 2) {
    return null;
  }
  return (
    <GeoJSONSource id="track" data={data}>
      <Layer
        id="track-line"
        type="line"
        style={{ lineColor: colors.primaryDark, lineWidth: TRACK_WIDTH, lineCap: 'round', lineJoin: 'round' }}
      />
    </GeoJSONSource>
  );
}
