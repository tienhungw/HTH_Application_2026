import { useMemo } from 'react';
import { GeoJSONSource, Layer } from '@maplibre/maplibre-react-native';
import { colors } from '@/constants/theme';
import type { LatLng } from './geo';

/**
 * Vị trí hiện tại lấy từ toạ độ THIẾT BỊ (LiveRunUpdate.latitude / longitude), không dùng GPS điện thoại:
 * chấm lam viền trắng trong quầng lam nhạt (Main.dc.html).
 */
export type UserPositionLayerProps = { point: LatLng | null };

export function UserPositionLayer({ point }: UserPositionLayerProps) {
  const data = useMemo<GeoJSON.FeatureCollection>(
    () => ({
      type: 'FeatureCollection',
      features: point
        ? [{ type: 'Feature', properties: {}, geometry: { type: 'Point', coordinates: [point.lng, point.lat] } }]
        : [],
    }),
    [point],
  );
  return (
    <GeoJSONSource id="user-position" data={data}>
      <Layer
        id="user-position-halo"
        type="circle"
        style={{ circleRadius: 13, circleColor: colors.primary, circleOpacity: 0.18 }}
      />
      <Layer
        id="user-position-dot"
        type="circle"
        style={{
          circleRadius: 6.5,
          circleColor: colors.primary,
          circleStrokeColor: colors.white,
          circleStrokeWidth: 2.5,
        }}
      />
    </GeoJSONSource>
  );
}
