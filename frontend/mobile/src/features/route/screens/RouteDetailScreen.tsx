import { useMemo, useRef, useState } from 'react';
import { ActivityIndicator, Pressable, StyleSheet, View, useWindowDimensions } from 'react-native';
import { router, useLocalSearchParams } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { MapBase, RouteLayer, bboxOf, type MapBaseRef, type Position } from '@/components/map';
import { Button, ErrorState, Header, Icon, Screen, Tag, Text } from '@/components/ui';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { useDeviceReadiness, useScreenPolling } from '@/features/device';
import { useMyProfile } from '@/features/profile';
import { startRunErrorAction, useStartRun, type StartRunAction } from '@/features/run';
import { useCurrentLocation } from '@/hooks/useCurrentLocation';
import { formatDistanceValue, formatNumber } from '@/utils/format';
import { HealthConfirmSheet } from '../components/HealthConfirmSheet';
import { ScoreBars } from '../components/ScoreBars';
import { WeatherLine } from '../components/WeatherLine';
import { routeDetailError } from '../errors';
import { needsHealthConfirm } from '../goal';
import { useRouteDetail } from '../hooks';
import { useRouteStore } from '../store';
import { useTheme } from '@/hooks/useTheme';

/**
 * E4 Chi tiết tuyến (E4-RouteDetail.dc.html).
 * - Dữ liệu từ cache của E3 (cùng requestId); mở trực tiếp bằng routeId → GET /routes/{routeId}; 8006 → báo, về E1.
 * - Bản đồ lớn: một tuyến, ghim xuất phát / kết thúc, fit theo khung tuyến, nút + chấm vị trí của tôi.
 * - Hàng số liệu (icon tròn · giá trị · nhãn, ngăn bằng vạch dọc): quãng đường, thời gian ước tính, calo (thiếu thì ẩn). "Vì sao tuyến này" (D12). Thời tiết gọn.
 * - "Bắt đầu chạy": thiết bị chưa sẵn sàng → khóa + lý do + link sang D1 (trạng thái làm mới 10 giây/lần khi màn mở);
 *   sẵn sàng → POST /runs {routeId} (useStartRun của features/run) → E5, thay E1–E4 (back từ E5 không về E4).
 *   Lỗi (APP_SPEC bảng E4): 7003 → mở E5; 7005 / 7006 → báo + link D1; 7007 → Sheet E2 rồi tự gửi lại;
 *   7008 → tuyến không còn → về E3 sinh lại gợi ý; 7014 → thiết bị đang được tài khoản khác dùng; 7009 → Thử lại.
 */
const MAP_RATIO = 0.4;

/** Vào E5 và bỏ E1–E4 khỏi stack: back từ E5 không quay về E4. */
function openLive() {
  if (router.canDismiss()) {
    router.dismissAll();
  }
  router.replace('/run/live');
}

export function RouteDetailScreen() {
  const styles = useStyles();
  const { colors } = useTheme();
  const { t } = useTranslation();
  const { routeId, invite } = useLocalSearchParams<{ routeId: string; invite?: string }>();
  const { height } = useWindowDimensions();
  const detail = useRouteDetail(routeId);
  const readiness = useDeviceReadiness({ poll: useScreenPolling() });
  const location = useCurrentLocation({ auto: false });
  const map = useRef<MapBaseRef>(null);
  const startRun = useStartRun();
  const profile = useMyProfile();
  const [startError, setStartError] = useState<StartRunAction | null>(null);
  const [healthOpen, setHealthOpen] = useState(false);

  const route = detail.route;
  const coords = useMemo(() => (route?.geometry.coordinates ?? []) as Position[], [route]);
  const mapRoutes = useMemo(
    () => (route ? [{ id: route.properties.routeId, coordinates: coords }] : []),
    [route, coords],
  );
  const bbox = useMemo(() => bboxOf(coords), [coords]);
  const p = route?.properties;
  const rank = p?.rank ?? null;

  const locate = async () => {
    const pos = await location.refresh();
    if (pos) {
      map.current?.flyTo(pos);
    }
  };

  const goal = { pathname: '/run/goal' as const, params: invite ? { invite } : {} };
  const back = () => (router.canGoBack() ? router.back() : router.replace(goal));

  const start = async () => {
    if (!routeId || startRun.isPending) {
      return;
    }
    setStartError(null);
    try {
      await startRun.mutateAsync(routeId);
      useRouteStore.getState().clear();
      openLive();
    } catch (e) {
      const action = startRunErrorAction(e);
      if (action.kind === 'openLive') {
        openLive();
      } else if (action.kind === 'openHealth') {
        setHealthOpen(true);
      } else if (action.kind === 'routeGone') {
        regenerate();
      } else {
        setStartError(action);
      }
    }
  };

  /** 7008: tuyến không còn → xóa lần gợi ý cũ, về E3 với cùng mục tiêu và điểm xuất phát để sinh lại. */
  const regenerate = () => {
    useRouteStore.getState().clear();
    const startPoint = detail.route?.properties.startPoint;
    if (detail.goal && startPoint) {
      router.dismissTo(goal);
      router.push({
        pathname: '/run/suggestions',
        params: {
          goalType: detail.goal.goalType,
          goalValue: String(detail.goal.goalValue),
          latitude: String(startPoint.lat),
          longitude: String(startPoint.lng),
          ...(invite ? { invite } : {}),
        },
      });
    } else {
      router.replace(goal);
    }
  };

  let content;
  if (detail.isPending) {
    content = (
      <View style={styles.center} testID="route-detail-loading">
        <ActivityIndicator color={colors.primary} />
      </View>
    );
  } else if (!route || !p) {
    const err = routeDetailError(detail.error);
    content = (
      <ErrorState
        title={err.notFound ? err.message : t('route.errors.title')}
        message={err.notFound ? undefined : err.message}
        actionLabel={err.notFound ? t('route.errors.backToGoal') : t('common.retry')}
        onAction={() => (err.notFound ? router.replace(goal) : void detail.refetch())}
        testID="route-detail-error"
      />
    );
  } else {
    content = (
      <>
        <MapBase
          ref={map}
          style={{ height: Math.round(height * MAP_RATIO) }}
          initialBounds={bbox}
          onLocatePress={() => void locate()}
          locating={location.status === 'locating'}
          showUserLocation={location.status === 'ready'}
          testID="route-detail-map"
        >
          <RouteLayer routes={mapRoutes} selectedId={p.routeId} />
        </MapBase>
        <View style={styles.body}>
          <View style={styles.stats} testID="route-stats">
            {[
              {
                id: 'distance',
                icon: 'run' as const,
                color: colors.primary,
                value: `${formatDistanceValue(p.distanceM)} km`,
                label: t('route.detail.distance'),
              },
              typeof p.estimatedDurationSec === 'number'
                ? {
                    id: 'duration',
                    icon: 'watch' as const,
                    color: colors.orange,
                    value: t('route.detail.minutesValue', {
                      count: Math.max(1, Math.round(p.estimatedDurationSec / 60)),
                    }),
                    label: t('route.detail.duration'),
                  }
                : null,
              typeof p.estimatedCalories === 'number'
                ? {
                    id: 'calories',
                    icon: 'heart' as const,
                    color: colors.purple,
                    value: `${formatNumber(p.estimatedCalories)} kcal`,
                    label: t('route.detail.calories'),
                  }
                : null,
            ]
              .filter((x) => x !== null)
              .map((x, i) => (
                <View key={x.id} style={[styles.stat, i > 0 && styles.statDivider]} testID={`kpi-${x.id}`}>
                  <View style={[styles.statIcon, { backgroundColor: colors.chip }]}>
                    <Icon name={x.icon} size={sizes.iconSm} color={x.color} />
                  </View>
                  <Text style={styles.statValue} numberOfLines={1} adjustsFontSizeToFit minimumFontScale={0.8}>
                    {x.value}
                  </Text>
                  <Text style={styles.statLabel} numberOfLines={2}>
                    {x.label}
                  </Text>
                </View>
              ))}
          </View>
          <WeatherLine weather={detail.weather} showDark testID="route-detail-weather" />
          <ScoreBars breakdown={p.scoreBreakdown} />
        </View>
      </>
    );
  }

  const ready = readiness === 'ready';
  return (
    <Screen
      header={
        <Header
          title={rank ? t('route.detail.title', { rank }) : t('route.detail.titleNoRank')}
          onBack={back}
          right={rank === 1 ? <Tag label={t('route.card.recommended')} tone="blue" /> : undefined}
        />
      }
      scroll
      padded={false}
      edges={['top', 'bottom']}
      footer={
        route && p && invite ? (
          <Button
            title={t('route.invite.choose')}
            size="lg"
            onPress={() =>
              router.push({ pathname: '/social/invite/[userId]', params: { userId: invite, routeId: p.routeId } })
            }
            testID="route-invite"
          />
        ) : route && p ? (
          <>
            <Button
              title={t('route.detail.start')}
              size="lg"
              disabled={!ready}
              loading={readiness === 'loading' || startRun.isPending}
              onPress={() => void start()}
              testID="route-start"
            />
            {startError && ready ? (
              <View style={styles.reason} accessibilityRole="alert" testID="route-start-error">
                <Text variant="caption" color={colors.dangerText}>
                  {startError.kind === 'openLive' || startError.kind === 'openHealth' ? '' : startError.message}
                </Text>
                {startError.kind === 'device' ? (
                  <Pressable accessibilityRole="link" onPress={() => router.push('/account/device')} hitSlop={12}>
                    <Text variant="caption" weight="semibold" color={colors.primary}>
                      {t('route.detail.openDevice')}
                    </Text>
                  </Pressable>
                ) : null}
              </View>
            ) : null}
            {!ready && readiness !== 'loading' ? (
              <View style={styles.reason} testID="route-start-reason">
                <Text variant="caption" color={colors.dangerText}>
                  {t('route.detail.needDevice')}
                </Text>
                <Pressable
                  accessibilityRole="link"
                  onPress={() => router.push('/account/device')}
                  hitSlop={12}
                  testID="route-start-device"
                >
                  <Text variant="caption" weight="semibold" color={colors.primary}>
                    {t('route.detail.openDevice')}
                  </Text>
                </Pressable>
              </View>
            ) : null}
          </>
        ) : undefined
      }
    >
      {content}
      {healthOpen ? (
        <HealthConfirmSheet
          visible
          profile={profile.data}
          needDob={needsHealthConfirm(profile.data, 'CALORIES', true).needDob}
          needWeight
          onClose={() => setHealthOpen(false)}
          onSaved={() => {
            setHealthOpen(false);
            void start();
          }}
        />
      ) : null}
    </Screen>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    center: { flex: 1, alignItems: 'center', justifyContent: 'center', paddingVertical: spacing.xxxl },
    body: { paddingHorizontal: spacing.screen, paddingTop: spacing.lg, gap: spacing.lg + spacing.xxs },
    stats: {
      flexDirection: 'row',
      paddingVertical: spacing.md,
      borderRadius: radius.card,
      borderWidth: sizes.border,
      borderColor: colors.line,
      backgroundColor: colors.surface,
    },
    stat: { flex: 1, alignItems: 'center', gap: spacing.xs, paddingHorizontal: spacing.xs },
    statDivider: { borderLeftWidth: sizes.border, borderLeftColor: colors.line },
    statIcon: { width: 36, height: 36, borderRadius: radius.pill, alignItems: 'center', justifyContent: 'center' },
    statValue: { fontFamily: fonts.semibold, fontSize: fontSizes.xl, color: colors.ink },
    statLabel: { fontFamily: fonts.regular, fontSize: fontSizes.sm, color: colors.muted, textAlign: 'center' },
    reason: { flexDirection: 'row', justifyContent: 'center', alignItems: 'center', gap: spacing.sm, flexWrap: 'wrap' },
  });
}
