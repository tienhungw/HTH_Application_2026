import { StyleSheet, View } from 'react-native';
import { ViewAnnotation } from '@maplibre/maplibre-react-native';
import { radius } from '@/constants/theme';
import { toLatLng, toPosition, type LatLng } from './geo';
import { useTheme } from '@/hooks/useTheme';

/**
 * Ghim điểm xuất phát kéo được (E1): giữ ghim rồi kéo để dời (E1-Goal.dc.html "giữ để dời").
 * Hình theo wireframe: chấm lam viền trắng 3 trong quầng lam nhạt.
 */
export type StartPinLayerProps = {
  point: LatLng;
  onDragEnd: (point: LatLng) => void;
};

const HALO = 36;
const DOT = 14;

export function StartPinLayer({ point, onDragEnd }: StartPinLayerProps) {
  const styles = useStyles();
  return (
    <ViewAnnotation
      id="start-pin"
      lngLat={toPosition(point)}
      anchor="center"
      draggable
      onDragEnd={(e) => onDragEnd(toLatLng(e.nativeEvent.lngLat))}
    >
      <View style={styles.halo} testID="start-pin">
        <View style={styles.dot} />
      </View>
    </ViewAnnotation>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    halo: {
      width: HALO,
      height: HALO,
      borderRadius: radius.pill,
      backgroundColor: colors.primarySoft,
      alignItems: 'center',
      justifyContent: 'center',
    },
    dot: {
      width: DOT,
      height: DOT,
      borderRadius: radius.pill,
      backgroundColor: colors.primary,
      borderWidth: 3,
      borderColor: colors.white,
    },
  });
}
