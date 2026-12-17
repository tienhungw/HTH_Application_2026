import { forwardRef, useImperativeHandle, useRef, useState, type ReactNode } from 'react';
import { ActivityIndicator, Pressable, StyleSheet, View, type StyleProp, type ViewStyle } from 'react-native';
import { Camera, Map, NativeUserLocation, type CameraRef } from '@maplibre/maplibre-react-native';
import { useTranslation } from 'react-i18next';
import { Button } from '@/components/ui/Button';
import { Icon } from '@/components/ui/Icon';
import { Text } from '@/components/ui/Text';
import { config } from '@/constants/config';
import {
  MAP_DEFAULT_CENTER,
  MAP_DEFAULT_ZOOM,
  MAP_MAX_BOUNDS,
  MAP_MIN_ZOOM,
  MAP_POINT_ZOOM,
  darkStyleUrl,
} from '@/constants/map';
import { colors, radius, shadows, sizes, spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/useTheme';
import { fitPadding, toLatLng, toPosition, type BBox, type LatLng, type Padding } from './geo';

/**
 * Bản đồ nền Stadia (APP_SPEC 12). Chỉ thư mục components/map được import MapLibre.
 * - style = EXPO_PUBLIC_MAP_STYLE_URL (key nằm trong URL ở .env, không ghi vào code); dark → alidade_smooth_dark.
 * - Attribution BẮT BUỘC với Stadia: luôn hiện (attribution = true), không ẩn.
 * - maxBounds = vùng có dữ liệu tuyến, minZoom 10.
 * - Style tải lỗi (mất mạng, sai key 401/403, hết hạn mức 429) → lớp phủ "Không tải được bản đồ" + Thử lại; phần còn
 *   lại của màn không bị ảnh hưởng.
 * - Mỗi màn tối đa một MapBase; danh sách dùng RouteThumbnail (SVG), không mở MapView.
 * children: các lớp chồng (RouteLayer, StartPinLayer).
 */
export type MapBaseRef = {
  fitBounds: (bbox: BBox, padding?: Partial<Padding>) => void;
  flyTo: (point: LatLng, zoom?: number) => void;
  /** Dời camera nhẹ (theo vị trí khi đang chạy), giữ mức zoom hiện tại. */
  easeTo: (point: LatLng) => void;
};

export type MapBaseProps = {
  /** Khung nhìn ban đầu: bounds ưu tiên hơn center. */
  initialBounds?: BBox | null;
  initialCenter?: LatLng;
  initialZoom?: number;
  dark?: boolean;
  /** Hiện chấm vị trí người dùng (cần đã có quyền vị trí). */
  showUserLocation?: boolean;
  /** Có thì hiện nút "Về vị trí của tôi" (màn tự lấy vị trí rồi gọi ref.flyTo). */
  onLocatePress?: () => void;
  locating?: boolean;
  onPress?: (point: LatLng) => void;
  /** Khung đang nhìn thấy sau mỗi lần camera dừng. */
  onViewportChange?: (bbox: BBox) => void;
  /** Người dùng tự kéo / zoom bản đồ (E5: ngừng tự theo vị trí). */
  onUserGesture?: () => void;
  children?: ReactNode;
  style?: StyleProp<ViewStyle>;
  testID?: string;
};

export const MapBase = forwardRef<MapBaseRef, MapBaseProps>(function MapBase(
  {
    initialBounds,
    initialCenter = MAP_DEFAULT_CENTER,
    initialZoom = MAP_DEFAULT_ZOOM,
    dark,
    showUserLocation = false,
    onLocatePress,
    locating = false,
    onPress,
    onViewportChange,
    onUserGesture,
    children,
    style,
    testID = 'map',
  },
  ref,
) {
  const { isDark } = useTheme();
  const darkMode = dark ?? isDark;
  const { t } = useTranslation();
  const camera = useRef<CameraRef>(null);
  const [failed, setFailed] = useState(false);
  const [attempt, setAttempt] = useState(0);

  useImperativeHandle(ref, () => ({
    fitBounds: (bbox, padding) => camera.current?.fitBounds(bbox, { padding: fitPadding(padding), duration: 500 }),
    flyTo: (point, zoom = MAP_POINT_ZOOM) => camera.current?.flyTo({ center: toPosition(point), zoom, duration: 600 }),
    easeTo: (point) => camera.current?.easeTo({ center: toPosition(point), duration: 800 }),
  }));

  const mapStyle = darkMode ? darkStyleUrl(config.mapStyleUrl) : config.mapStyleUrl;
  const initialViewState = initialBounds
    ? { bounds: initialBounds, padding: fitPadding() }
    : { center: toPosition(initialCenter), zoom: initialZoom };

  return (
    <View style={[styles.wrap, style]} testID={testID}>
      <Map
        key={attempt}
        style={StyleSheet.absoluteFill}
        mapStyle={mapStyle}
        attribution
        attributionPosition={{ bottom: 6, left: 8 }}
        logo={false}
        compass={false}
        touchPitch={false}
        onDidFailLoadingMap={() => setFailed(true)}
        onDidFinishLoadingStyle={() => setFailed(false)}
        onPress={onPress ? (e) => onPress(toLatLng(e.nativeEvent.lngLat)) : undefined}
        onRegionWillChange={
          onUserGesture
            ? (e) => {
                if (e.nativeEvent.userInteraction) {
                  onUserGesture();
                }
              }
            : undefined
        }
        onRegionDidChange={onViewportChange ? (e) => onViewportChange(e.nativeEvent.bounds as BBox) : undefined}
      >
        <Camera ref={camera} initialViewState={initialViewState} maxBounds={MAP_MAX_BOUNDS} minZoom={MAP_MIN_ZOOM} />
        {showUserLocation ? <NativeUserLocation /> : null}
        {children}
      </Map>

      {onLocatePress ? (
        <Pressable
          accessibilityRole="button"
          accessibilityLabel={t('map.locate')}
          onPress={onLocatePress}
          style={({ pressed }) => [styles.locate, pressed && styles.pressed]}
          testID={`${testID}-locate`}
        >
          {locating ? <ActivityIndicator color={colors.primary} /> : <Icon name="locate" color={colors.ink} />}
        </Pressable>
      ) : null}

      {failed ? (
        <View style={styles.failed} testID={`${testID}-failed`}>
          <Text variant="bodySm" weight="semibold" align="center">
            {t('map.loadFailed')}
          </Text>
          <Button
            title={t('common.retry')}
            variant="secondary"
            onPress={() => {
              setFailed(false);
              setAttempt((n) => n + 1);
            }}
            testID={`${testID}-retry`}
          />
        </View>
      ) : null}
    </View>
  );
});

const styles = StyleSheet.create({
  wrap: { overflow: 'hidden', backgroundColor: colors.chip },
  locate: {
    position: 'absolute',
    right: spacing.md,
    bottom: spacing.xxxl,
    width: sizes.touch,
    height: sizes.touch,
    borderRadius: radius.pill,
    backgroundColor: colors.surface,
    alignItems: 'center',
    justifyContent: 'center',
    ...shadows.card,
  },
  pressed: { opacity: 0.85 },
  failed: {
    ...StyleSheet.absoluteFill,
    alignItems: 'center',
    justifyContent: 'center',
    gap: spacing.md,
    padding: spacing.xl,
    backgroundColor: colors.chip,
  },
});
