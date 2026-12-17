import { useMutation, useQuery, useQueryClient, type QueryClient } from '@tanstack/react-query';
import { routeApi } from './api';
import type { RouteFeature, SuggestionRequest, SuggestionResponse, WeatherSnapshot } from './types';

export const routeKeys = {
  suggestions: ['route', 'suggestion'] as const,
  suggestion: (requestId: string) => ['route', 'suggestion', requestId] as const,
  route: (routeId: string) => ['route', 'detail', routeId] as const,
  weather: (lat: number, lng: number) => ['route', 'weather', lat.toFixed(3), lng.toFixed(3)] as const,
};

/** Thời tiết tại điểm xuất phát (E1). Server cache 15 phút theo ô 0,05°: app giữ 15 phút. */
export function useWeather(point: { lat: number; lng: number } | null) {
  return useQuery({
    queryKey: point ? routeKeys.weather(point.lat, point.lng) : ['route', 'weather', 'none'],
    queryFn: () => routeApi.weather((point as { lat: number }).lat, (point as { lng: number }).lng),
    enabled: point !== null,
    staleTime: 15 * 60 * 1000,
  });
}

/** POST /routes/suggestions (useMutation, có thể hủy bằng AbortController). Kết quả ghi vào cache theo requestId. */
export function useSuggest() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: ({ body, signal }: { body: SuggestionRequest; signal?: AbortSignal }) => routeApi.suggest(body, signal),
    onSuccess: (result) => {
      client.setQueryData(routeKeys.suggestion(result.requestId), result);
    },
  });
}

/** GET /routes/suggestions/{requestId}: mở lại lần gợi ý (có cache thì dùng luôn, không gọi lại). */
export function useSuggestion(requestId: string | null) {
  return useQuery({
    queryKey: requestId ? routeKeys.suggestion(requestId) : ['route', 'suggestion', 'none'],
    queryFn: () => routeApi.getSuggestion(requestId as string),
    enabled: requestId !== null,
    staleTime: Infinity,
    gcTime: 60 * 60 * 1000,
  });
}

export type CachedRoute = {
  route: RouteFeature;
  weather: WeatherSnapshot | null;
  requestId: string | null;
  /** Mục tiêu của lần gợi ý (để sinh lại khi tuyến không còn, 7008). */
  goal: { goalType: string; goalValue: number } | null;
};

/** Tìm tuyến trong cache các lần gợi ý (E3 → E4 không gọi lại). */
export function findRouteInCache(client: QueryClient, routeId: string): CachedRoute | null {
  for (const [, data] of client.getQueriesData<SuggestionResponse>({ queryKey: routeKeys.suggestions })) {
    const route = data?.routes?.features?.find((f) => f.properties.routeId === routeId);
    if (data && route) {
      return {
        route,
        weather: data.weather ?? null,
        requestId: data.requestId,
        goal: { goalType: data.goalType, goalValue: data.goalValue },
      };
    }
  }
  return null;
}

/** E4: lấy từ cache của E3 (cùng requestId); mở trực tiếp bằng routeId → GET /routes/{routeId}. */
export function useRouteDetail(routeId: string | undefined) {
  const client = useQueryClient();
  const cached = routeId ? findRouteInCache(client, routeId) : null;
  const query = useQuery({
    queryKey: routeKeys.route(routeId ?? 'none'),
    queryFn: () => routeApi.getRoute(routeId as string),
    enabled: !!routeId && cached === null,
    staleTime: Infinity,
  });
  return {
    route: cached?.route ?? query.data ?? null,
    weather: cached?.weather ?? null,
    goal: cached?.goal ?? null,
    isPending: cached === null && query.isPending,
    error: cached === null ? query.error : null,
    refetch: query.refetch,
  };
}
