import { useCallback, useEffect, useEffectEvent, useMemo, useRef, useState } from 'react';
import { FlatList, StyleSheet, View, useWindowDimensions } from 'react-native';
import { router, useLocalSearchParams } from 'expo-router';
import { useTranslation } from 'react-i18next';
import {
  MapBase,
  RouteLayer,
  bboxContainsBbox,
  bboxOf,
  mergeBbox,
  type BBox,
  type MapBaseRef,
  type MapRoute,
  type Position,
} from '@/components/map';
import { ErrorState, Header, Screen } from '@/components/ui';
import { spacing } from '@/constants/theme';
import { useMyProfile } from '@/features/profile';
import { RouteCard } from '../components/RouteCard';
import { SuggestionsSkeleton } from '../components/SuggestionsSkeleton';
import { HealthConfirmSheet } from '../components/HealthConfirmSheet';
import { WeatherLine } from '../components/WeatherLine';
import { suggestionErrorAction, type SuggestionErrorAction } from '../errors';
import { formatGoalValue, goalFromApi, needsHealthConfirm } from '../goal';
import { useSuggest, useSuggestion } from '../hooks';
import { suggestionKey, useRouteStore } from '../store';
import { RouteError, type GoalType, type RouteFeature, type SuggestionRequest, type SuggestionsParams } from '../types';

/**
 * E3 Gợi ý tuyến, tối đa 5 (E3-Suggestions.dc.html). Tiêu đề ghi đúng số tuyến tìm được.
 * - POST /routes/suggestions (useMutation, timeout 30 giây); đang chờ: skeleton; rời màn → hủy request (AbortController).
 * - requestId lưu trong store và tham số route: mở lại → GET /routes/suggestions/{requestId}, không sinh lại;
 *   8005 → xóa requestId, về E1.
 * - Bản đồ ~45% chiều cao vẽ mọi tuyến tìm được; chọn trên bản đồ hoặc danh sách đều đổi tuyến đang chọn; camera chỉ fit lại
 *   khi tuyến mới nằm ngoài khung đang nhìn. Danh sách dùng RouteThumbnail (không MapView).
 * - Lỗi: 8001 / 8002 / 8003 / 1001 → về E1; 8004 → mở E2 rồi tự gửi lại; 8008, mất mạng → Thử lại.
 */
const MAP_RATIO = 0.45;

/** Về E1; đang chọn tuyến để mời chạy thì giữ ?invite (dismissTo / replace bỏ tham số cũ của E1). */
function backToGoal(invite?: string) {
  const goal = { pathname: '/run/goal' as const, params: invite ? { invite } : {} };
  if (router.canDismiss()) {
    router.dismissTo(goal);
  } else {
    router.replace(goal);
  }
}

function parseParams(p: SuggestionsParams): SuggestionRequest | null {
  const goalType = p.goalType === 'CALORIES' ? 'CALORIES' : p.goalType === 'DISTANCE' ? 'DISTANCE' : null;
  const goalValue = Number(p.goalValue);
  const latitude = Number(p.latitude);
  const longitude = Number(p.longitude);
  if (!goalType || ![goalValue, latitude, longitude].every(Number.isFinite)) {
    return null;
  }
  return { goalType, goalValue, latitude, longitude, routeType: 'LOOP' };
}

export function SuggestionsScreen() {
  const { t } = useTranslation();
  const params = useLocalSearchParams<SuggestionsParams>();
  const { height } = useWindowDimensions();
  const mapHeight = Math.round(height * MAP_RATIO);
  const body = useMemo(() => parseParams(params), [params]);
  const key = body ? suggestionKey(body.goalType, body.goalValue, body.latitude, body.longitude) : null;
  const stored = useRouteStore((s) => (key && s.key === key ? s.requestId : null));
  const setRequest = useRouteStore((s) => s.setRequest);
  const clearRequest = useRouteStore((s) => s.clear);

  const [requestId, setRequestId] = useState<string | null>(params.requestId ?? stored);
  const suggestion = useSuggestion(requestId);
  const { mutateAsync: suggest } = useSuggest();
  const profile = useMyProfile();
  const abort = useRef<AbortController | null>(null);
  const [failure, setFailure] = useState<SuggestionErrorAction | null>(null);
  const [healthOpen, setHealthOpen] = useState(false);
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const map = useRef<MapBaseRef>(null);
  const list = useRef<FlatList<RouteFeature>>(null);
  const viewport = useRef<BBox | null>(null);

  // Mọi cập nhật state nằm trong callback của promise (sau khi server trả lời), không chạy đồng bộ trong effect
  const run = useCallback((): Promise<void> => {
    if (!body || !key) {
      return Promise.resolve();
    }
    abort.current?.abort();
    const controller = new AbortController();
    abort.current = controller;
    return suggest({ body, signal: controller.signal }).then(
      (result) => {
        setRequest(key, result.requestId);
        setRequestId(result.requestId);
        router.setParams({ requestId: result.requestId });
      },
      (e: unknown) => {
        if (controller.signal.aborted) {
          return; // rời màn: bỏ qua
        }
        const action = suggestionErrorAction(e);
        if (action.kind === 'openHealth') {
          setHealthOpen(true);
        } else {
          setFailure(action);
        }
      },
    );
  }, [body, key, suggest, setRequest]);

  // Vào màn: chưa có requestId thì sinh tuyến (chỉ một lần); rời màn thì hủy request đang chạy
  const onEnter = useEffectEvent(() => {
    if (requestId === null) {
      void run();
    }
  });
  useEffect(() => {
    onEnter();
    return () => abort.current?.abort();
  }, []);

  // Mở lại bằng requestId mà server báo 8005 → xóa, về E1
  const getError = suggestion.isError ? suggestionErrorAction(suggestion.error) : null;
  const data = suggestion.data;
  // Server trả danh sách rỗng: coi như không tìm được tuyến (8002), không để màn trống
  const empty: SuggestionErrorAction | null =
    data && data.routes.features.length === 0
      ? { kind: 'backToGoal', code: RouteError.NO_ROUTE_FOUND, message: t('route.errors.noRoute'), changePoint: false }
      : null;
  const shownFailure: SuggestionErrorAction | null =
    failure ?? (getError && getError.kind !== 'openHealth' ? getError : null) ?? empty;

  const routes = useMemo(
    () => [...(data?.routes.features ?? [])].sort((a, b) => (a.properties.rank ?? 99) - (b.properties.rank ?? 99)),
    [data],
  );
  const mapRoutes = useMemo<MapRoute[]>(
    () => routes.map((r) => ({ id: r.properties.routeId, coordinates: r.geometry.coordinates as Position[] })),
    [routes],
  );
  const allBbox = useMemo(() => mergeBbox(mapRoutes.map((r) => bboxOf(r.coordinates))), [mapRoutes]);
  const selected = selectedId ?? routes[0]?.properties.routeId ?? null;

  const select = useCallback(
    (routeId: string, from: 'map' | 'list') => {
      setSelectedId(routeId);
      const route = mapRoutes.find((r) => r.id === routeId);
      const box = route ? bboxOf(route.coordinates) : null;
      if (box && viewport.current && !bboxContainsBbox(viewport.current, box)) {
        map.current?.fitBounds(box);
      }
      if (from === 'map') {
        const index = routes.findIndex((r) => r.properties.routeId === routeId);
        if (index >= 0) {
          list.current?.scrollToIndex({ index, viewPosition: 0.3, animated: true });
        }
      }
    },
    [mapRoutes, routes],
  );

  const invite = params.invite;
  const openDetail = useCallback(
    (routeId: string) => {
      router.push({ pathname: '/run/route/[routeId]', params: { routeId, ...(invite ? { invite } : {}) } });
    },
    [invite],
  );

  const goalType = (data?.goalType ?? body?.goalType ?? 'DISTANCE') as GoalType;
  const goal = goalFromApi(goalType, data?.goalValue ?? body?.goalValue ?? 0);
  const goalText = `${formatGoalValue(goal.type, goal.value)} ${t(`route.goal.unit.${goal.type}`)}`;
  const title = shownFailure
    ? t('route.suggestions.titleNone', { goal: goalText })
    : data
      ? t('route.suggestions.title', { count: routes.length, goal: goalText })
      : t('route.suggestions.titleLoading', { goal: goalText });

  let content;
  if (shownFailure) {
    const f = shownFailure;
    content = (
      <ErrorState
        title={f.kind === 'retry' && f.offline ? t('route.errors.offlineTitle') : t('route.errors.title')}
        badge={f.kind === 'retry' && f.offline ? t('route.errors.offlineBadge') : undefined}
        message={f.kind === 'openHealth' ? undefined : f.message}
        actionLabel={
          f.kind === 'retry'
            ? t('common.retry')
            : f.kind === 'backToGoal' && f.changePoint
              ? t('route.errors.changePoint')
              : t('route.errors.backToGoal')
        }
        onAction={() => {
          if (f.kind === 'retry') {
            setFailure(null);
            if (requestId && suggestion.isError) {
              void suggestion.refetch();
            } else {
              void run();
            }
          } else {
            if (f.kind === 'expired') {
              clearRequest();
            }
            backToGoal(params.invite);
          }
        }}
        testID="suggestions-error"
      />
    );
  } else if (!data) {
    content = <SuggestionsSkeleton mapHeight={mapHeight} />;
  } else {
    content = (
      <FlatList
        ref={list}
        data={routes}
        keyExtractor={(r) => r.properties.routeId}
        extraData={selected}
        ListHeaderComponent={
          <View>
            <MapBase
              ref={map}
              style={{ height: mapHeight }}
              initialBounds={allBbox}
              onViewportChange={(b) => {
                viewport.current = b;
              }}
              testID="suggestions-map"
            >
              <RouteLayer routes={mapRoutes} selectedId={selected} onPressRoute={(id) => select(id, 'map')} />
            </MapBase>
            <WeatherLine weather={data.weather} variant="strip" showDark testID="suggestions-weather" />
          </View>
        }
        renderItem={({ item }) => (
          <RouteCard
            route={item}
            selected={item.properties.routeId === selected}
            onPress={(id) => select(id, 'list')}
            onDetail={openDetail}
          />
        )}
        onScrollToIndexFailed={() => undefined}
        contentContainerStyle={styles.list}
        testID="suggestions-list"
      />
    );
  }

  const health = needsHealthConfirm(profile.data, goalType, true);
  return (
    <Screen header={<Header title={title} />} padded={false} edges={['top', 'bottom']}>
      {content}
      {healthOpen ? (
        <HealthConfirmSheet
          visible
          profile={profile.data}
          needDob={health.needDob}
          needWeight={health.needWeight}
          onClose={() => {
            setHealthOpen(false);
            backToGoal(params.invite);
          }}
          onSaved={() => {
            setHealthOpen(false);
            void run();
          }}
        />
      ) : null}
    </Screen>
  );
}

const styles = StyleSheet.create({
  list: { paddingBottom: spacing.xxl },
});
