import { useEffect, useMemo, useRef, useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import {
  MapBase,
  RouteLayer,
  TrackLayer,
  UserPositionLayer,
  bboxOf,
  type MapBaseRef,
  type Position,
} from '@/components/map';
import { Text } from '@/components/ui';
import { radius, shadows, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { useLiveRun } from '@/stores/liveRun';

/**
 * Bản đồ E5: tuyến nhạt (routeGeometry), vệt đậm (track từ thiết bị), chấm vị trí hiện tại (toạ độ thiết bị, KHÔNG
 * dùng GPS điện thoại). Camera tự theo vị trí; người dùng kéo bản đồ thì ngừng theo và hiện nút "Về giữa".
 */
function routeCoordinates(geometry: unknown): Position[] {
  const coords = (geometry as { coordinates?: unknown } | null | undefined)?.coordinates;
  return Array.isArray(coords) ? (coords.filter((c) => Array.isArray(c) && c.length >= 2) as Position[]) : [];
}

export function LiveMap() {
  const { colors } = useTheme();
  const styles = createStyles(colors);

  const { t } = useTranslation();
  const map = useRef<MapBaseRef>(null);
  const geometry = useLiveRun((s) => s.session?.routeGeometry);
  const routeId = useLiveRun((s) => s.session?.routeId ?? 'route');
  const track = useLiveRun((s) => s.track);
  const lat = useLiveRun((s) => s.live?.latitude);
  const lng = useLiveRun((s) => s.live?.longitude);
  const [following, setFollowing] = useState(true);

  const coords = useMemo(() => routeCoordinates(geometry), [geometry]);
  const routes = useMemo(() => (coords.length > 1 ? [{ id: routeId, coordinates: coords }] : []), [coords, routeId]);
  const bbox = useMemo(() => bboxOf(coords), [coords]);
  const position = useMemo(
    () => (typeof lat === 'number' && typeof lng === 'number' ? { lat, lng } : null),
    [lat, lng],
  );

  useEffect(() => {
    if (following && position) {
      map.current?.easeTo(position);
    }
  }, [following, position]);

  return (
    <View style={styles.wrap}>
      <MapBase
        ref={map}
        style={styles.map}
        initialBounds={bbox}
        onUserGesture={() => setFollowing(false)}
        testID="live-map"
      >
        <RouteLayer routes={routes} selectedId={null} showEndpoints />
        <TrackLayer points={track} />
        <UserPositionLayer point={position} />
      </MapBase>
      {!following ? (
        <Pressable
          accessibilityRole="button"
          onPress={() => {
            setFollowing(true);
            if (position) {
              map.current?.easeTo(position);
            }
          }}
          style={styles.recenter}
          testID="live-recenter"
        >
          <Text variant="label" weight="semibold">
            {t('run.live.recenter')}
          </Text>
        </Pressable>
      ) : null}
    </View>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    wrap: {
      flex: 1,
      minHeight: 96,
      marginHorizontal: spacing.screen,
      borderRadius: radius.card,
      overflow: 'hidden',
      borderWidth: sizes.border,
      borderColor: colors.line,
    },
    map: { flex: 1 },
    recenter: {
      position: 'absolute',
      right: spacing.sm,
      top: spacing.sm,
      minHeight: sizes.touch,
      paddingHorizontal: spacing.md,
      borderRadius: radius.sm,
      backgroundColor: colors.surface,
      justifyContent: 'center',
      ...shadows.card,
    },
  });
