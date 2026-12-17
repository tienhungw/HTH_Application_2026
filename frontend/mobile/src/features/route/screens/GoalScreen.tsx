import { useEffect, useRef, useState } from 'react';
import { Linking, StyleSheet, View } from 'react-native';
import { router, useLocalSearchParams } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { MapBase, StartPinLayer, haversine, type MapBaseRef } from '@/components/map';
import { Button, Dialog, Header, Screen, Text, toast } from '@/components/ui';
import { MAP_DEFAULT_CENTER } from '@/constants/map';
import { radius, sizes, spacing } from '@/constants/theme';
import { DeviceReadyBanner, useDeviceReadiness, useScreenPolling } from '@/features/device';
import { useMyProfile } from '@/features/profile';
import { SosQuickButton } from '@/features/run';
import { useCurrentLocation } from '@/hooks/useCurrentLocation';
import { GoalPicker } from '../components/GoalPicker';
import { HealthConfirmSheet } from '../components/HealthConfirmSheet';
import { WeatherLine } from '../components/WeatherLine';
import { buildSuggestionRequest, defaultGoal, isInCoverage, needsHealthConfirm } from '../goal';
import { useWeather } from '../hooks';
import type { Goal, StartPoint } from '../types';
import { useTheme } from '@/hooks/useTheme';

/**
 * E1 Buổi chạy mới (E1-Goal.dc.html).
 * - Vào màn: trạng thái thiết bị (U1); chưa sẵn sàng → hộp thoại "Kết nối thiết bị" / "Xem tuyến trước" (vẫn xem tuyến được).
 *   Trạng thái làm mới 10 giây/lần khi màn đang mở; thiết bị sẵn sàng thì hộp thoại tự đóng và báo "Thiết bị đã kết nối".
 * - GET /users/me một lần để biết đã có ngày sinh, cân nặng chưa (E2).
 * - Bản đồ nhỏ (cao 220) + ghim xuất phát kéo được; chạm bản đồ để chọn điểm (khi không có quyền vị trí).
 * - Điểm ngoài vùng có dữ liệu → báo ngay, khóa "Tìm tuyến".
 * - Thời tiết: GET /routes/weather, gọi lại khi điểm đổi quá 500 m (debounce).
 * - ?invite={userId}: chọn tuyến để mời bạn chạy (không cần thiết bị, không hỏi kết nối); tham số đi tiếp E3 → E4.
 * - "Tìm tuyến": thiếu ngày sinh, hoặc mục tiêu calo mà thiếu cân nặng → E2 (Sheet) trước; đủ → E3.
 * - Nút SOS ở header (giữ 2 giây, POST /runs/sos): gửi được cả khi chưa chạy; ẩn ở chế độ mời bạn chạy.
 */
const MAP_HEIGHT = 220;
const WEATHER_MOVE_M = 500;
const WEATHER_DEBOUNCE_MS = 800;

export function GoalScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const { invite } = useLocalSearchParams<{ invite?: string }>();
  const readiness = useDeviceReadiness({ poll: useScreenPolling() });
  const profile = useMyProfile();
  const location = useCurrentLocation();
  const map = useRef<MapBaseRef>(null);
  const [goal, setGoal] = useState<Goal>(defaultGoal('DISTANCE'));
  const [start, setStart] = useState<StartPoint | null>(null);
  const [pinMoved, setPinMoved] = useState(false);
  const [weatherPoint, setWeatherPoint] = useState<StartPoint | null>(null);
  const [deviceDialog, setDeviceDialog] = useState<'pending' | 'open' | 'connected' | 'done'>('pending');
  const [healthSheet, setHealthSheet] = useState(false);
  const weather = useWeather(weatherPoint);

  // Hộp thoại thiết bị: một lần, khi đã biết trạng thái
  if (deviceDialog === 'pending' && readiness !== 'loading') {
    setDeviceDialog(readiness === 'notConnected' && !invite ? 'open' : 'done');
  } else if (deviceDialog === 'open' && readiness === 'ready') {
    setDeviceDialog('connected');
  }

  useEffect(() => {
    if (deviceDialog === 'connected') {
      toast.show(t('run.live.deviceOk'));
    }
  }, [deviceDialog, t]);

  // Vị trí đầu tiên: đặt làm điểm xuất phát nếu người dùng chưa tự dời ghim
  const point: StartPoint = start ?? (!pinMoved && location.position ? location.position : MAP_DEFAULT_CENTER);
  const hasPoint = start !== null || location.position !== null || location.status === 'denied';
  const inside = isInCoverage(point);

  useEffect(() => {
    if (!hasPoint || !inside) {
      return;
    }
    if (weatherPoint && haversine(weatherPoint, point) <= WEATHER_MOVE_M) {
      return;
    }
    const timer = setTimeout(() => setWeatherPoint(point), WEATHER_DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [point, weatherPoint, hasPoint, inside]);

  useEffect(() => {
    if (location.position && !pinMoved) {
      map.current?.flyTo(location.position);
    }
  }, [location.position, pinMoved]);

  const movePin = (p: StartPoint) => {
    setStart(p);
    setPinMoved(true);
  };

  const locate = async () => {
    const pos = await location.refresh();
    if (pos) {
      setStart(pos);
      map.current?.flyTo(pos);
    }
  };

  const goSuggestions = () => {
    const body = buildSuggestionRequest(goal, point);
    router.push({
      pathname: '/run/suggestions',
      params: {
        goalType: body.goalType,
        goalValue: String(body.goalValue),
        latitude: String(body.latitude),
        longitude: String(body.longitude),
        ...(invite ? { invite } : {}),
      },
    });
  };

  const check = needsHealthConfirm(profile.data, goal.type);
  const findRoutes = () => {
    if (check.open) {
      setHealthSheet(true);
    } else {
      goSuggestions();
    }
  };

  return (
    <Screen
      header={
        <Header
          title={invite ? t('route.invite.title') : t('route.goal.title')}
          right={invite ? undefined : <SosQuickButton />}
        />
      }
      scroll
      padded={false}
      edges={['top', 'bottom']}
      contentStyle={styles.content}
      footer={
        <Button
          title={t('route.goal.find')}
          size="lg"
          disabled={!hasPoint || !inside || profile.isPending}
          loading={profile.isPending}
          onPress={findRoutes}
          testID="goal-find"
        />
      }
    >
      <View style={styles.mapWrap}>
        <MapBase
          ref={map}
          style={styles.map}
          initialCenter={point}
          onPress={movePin}
          onLocatePress={() => void locate()}
          locating={location.status === 'locating'}
          showUserLocation={location.status === 'ready'}
          testID="goal-map"
        >
          <StartPinLayer point={point} onDragEnd={movePin} />
        </MapBase>
        <View style={styles.mapHint} pointerEvents="none">
          <Text variant="label">{t('route.goal.pinHint')}</Text>
        </View>
      </View>

      <View style={styles.body}>
        {!inside && hasPoint ? (
          <View style={styles.outside} accessibilityRole="alert" testID="goal-outside">
            <Text variant="label" color={colors.dangerText}>
              {t('route.goal.outside')}
            </Text>
          </View>
        ) : null}

        {location.status === 'denied' ? (
          <View style={styles.permission} testID="goal-location-denied">
            <Text variant="label" weight="semibold">
              {t('route.goal.locationDenied')}
            </Text>
            <Text variant="caption">{t('route.goal.locationDeniedHint')}</Text>
            <Button
              title={t('device.qr.openSettings')}
              variant="secondary"
              onPress={() => void Linking.openSettings()}
            />
          </View>
        ) : null}

        <GoalPicker goal={goal} onChange={setGoal} />

        <View style={styles.rows}>
          {weatherPoint && weather.data ? (
            <View style={styles.row}>
              <Text variant="label" weight="regular" color={colors.muted}>
                {t('route.goal.weather')}
              </Text>
              <View style={styles.rowValue}>
                <WeatherLine weather={weather.data} testID="goal-weather" />
              </View>
            </View>
          ) : null}
          {invite ? null : <DeviceReadyBanner readiness={readiness} />}
        </View>
      </View>

      <Dialog
        visible={deviceDialog === 'open'}
        title={t('route.device.title')}
        message={t('route.device.message')}
        confirmLabel={t('route.device.connect')}
        onConfirm={() => {
          setDeviceDialog('done');
          router.push('/account/device');
        }}
        cancelLabel={t('route.device.browse')}
        onCancel={() => setDeviceDialog('done')}
        testID="goal-device-dialog"
      />
      {healthSheet ? (
        <HealthConfirmSheet
          visible
          profile={profile.data}
          needDob={check.needDob}
          needWeight={check.needWeight}
          onClose={() => setHealthSheet(false)}
          onSaved={() => {
            setHealthSheet(false);
            goSuggestions();
          }}
        />
      ) : null}
    </Screen>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    content: { paddingBottom: spacing.xl },
    mapWrap: {
      height: MAP_HEIGHT,
      marginHorizontal: spacing.screen,
      borderRadius: radius.card,
      overflow: 'hidden',
      borderWidth: sizes.border,
      borderColor: colors.line,
    },
    map: { flex: 1 },
    mapHint: {
      position: 'absolute',
      left: spacing.sm + spacing.xxs,
      top: spacing.sm + spacing.xxs,
      backgroundColor: colors.surface,
      borderRadius: radius.sm - 2,
      paddingVertical: spacing.xs + spacing.xxs,
      paddingHorizontal: spacing.sm + spacing.xxs,
    },
    body: { paddingHorizontal: spacing.screen, paddingTop: spacing.xl, gap: spacing.lg + spacing.xxs },
    outside: { backgroundColor: colors.dangerSoft, borderRadius: radius.input, padding: spacing.md },
    permission: {
      gap: spacing.sm,
      padding: spacing.md + spacing.xxs,
      borderRadius: radius.card,
      backgroundColor: colors.surface,
      borderWidth: sizes.border,
      borderColor: colors.line,
    },
    rows: { gap: spacing.md, borderTopWidth: sizes.border, borderTopColor: colors.line, paddingTop: spacing.md },
    row: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', gap: spacing.md },
    rowValue: { flexShrink: 1, alignItems: 'flex-end' },
  });
}
