import { useMemo } from 'react';
import { GeoJSONSource, Layer } from '@maplibre/maplibre-react-native';
import { colors } from '@/constants/theme';
import { haversine, toLatLng, type Position } from './geo';

/**
 * Vẽ 1..n tuyến LineString (GeoJSON của backend, [kinh độ, vĩ độ], đưa thẳng vào nguồn GeoJSON).
 * - selectedId: tuyến đang chọn màu primary nét 6, nằm trên cùng; các tuyến khác xám nhạt nét 3 (E3-Suggestions).
 * - onPressRoute(routeId): chạm vào một tuyến.
 * - Ghim xuất phát / kết thúc của tuyến đang chọn (hoặc tuyến duy nhất); tuyến vòng (hai đầu cách < 25 m) chỉ một ghim.
 */
export type MapRoute = { id: string; coordinates: Position[] };

export type RouteLayerProps = {
  routes: MapRoute[];
  selectedId?: string | null;
  onPressRoute?: (routeId: string) => void;
  showEndpoints?: boolean;
};

const LOOP_TOLERANCE_M = 25;
const WIDTH_SELECTED = 6;
const WIDTH_OTHER = 3;
const PIN_RADIUS = 7;

export function RouteLayer({ routes, selectedId, onPressRoute, showEndpoints = true }: RouteLayerProps) {
  const selected = routes.find((r) => r.id === selectedId) ?? (routes.length === 1 ? routes[0] : undefined);

  const lines = useMemo<GeoJSON.FeatureCollection>(
    () => ({
      type: 'FeatureCollection',
      // tuyến đang chọn đặt cuối để vẽ sau cùng (nằm trên)
      features: [...routes]
        .sort((a, b) => Number(a.id === selected?.id) - Number(b.id === selected?.id))
        .map((r) => ({
          type: 'Feature',
          id: r.id,
          properties: { routeId: r.id, selected: r.id === selected?.id },
          geometry: { type: 'LineString', coordinates: r.coordinates },
        })),
    }),
    [routes, selected?.id],
  );

  const pins = useMemo<GeoJSON.FeatureCollection>(() => {
    const coords = selected?.coordinates ?? [];
    const start = coords[0];
    const end = coords[coords.length - 1];
    const features: GeoJSON.Feature[] = [];
    if (start) {
      features.push({
        type: 'Feature',
        properties: { kind: 'start' },
        geometry: { type: 'Point', coordinates: start },
      });
    }
    if (start && end && haversine(toLatLng(start), toLatLng(end)) > LOOP_TOLERANCE_M) {
      features.push({ type: 'Feature', properties: { kind: 'end' }, geometry: { type: 'Point', coordinates: end } });
    }
    return { type: 'FeatureCollection', features };
  }, [selected]);

  return (
    <>
      <GeoJSONSource
        id="routes"
        data={lines}
        hitbox={{ top: 12, right: 12, bottom: 12, left: 12 }}
        onPress={
          onPressRoute
            ? (e) => {
                const id = e.nativeEvent.features[0]?.properties?.routeId;
                if (typeof id === 'string') {
                  onPressRoute(id);
                }
              }
            : undefined
        }
      >
        <Layer
          id="routes-other"
          type="line"
          filter={['==', ['get', 'selected'], false]}
          style={{ lineColor: colors.offline, lineWidth: WIDTH_OTHER, lineCap: 'round', lineJoin: 'round' }}
        />
        <Layer
          id="routes-selected"
          type="line"
          filter={['==', ['get', 'selected'], true]}
          style={{ lineColor: colors.primary, lineWidth: WIDTH_SELECTED, lineCap: 'round', lineJoin: 'round' }}
        />
      </GeoJSONSource>
      {showEndpoints ? (
        <GeoJSONSource id="route-pins" data={pins}>
          <Layer
            id="route-pins-circle"
            type="circle"
            style={{
              circleRadius: PIN_RADIUS,
              circleColor: ['match', ['get', 'kind'], 'end', colors.ink, colors.white],
              circleStrokeColor: colors.ink,
              circleStrokeWidth: 3,
            }}
          />
        </GeoJSONSource>
      ) : null}
    </>
  );
}
