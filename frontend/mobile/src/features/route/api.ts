import { api } from '@/lib/api-client';
import {
  SUGGESTION_TIMEOUT_MS,
  type RouteFeature,
  type SuggestionRequest,
  type SuggestionResponse,
  type WeatherSnapshot,
} from './types';

/** route-service (FastAPI, ApiResponse giống các service Java). */
const ROUTES = '/api/v1/routes';

export const routeApi = {
  /** POST /routes/suggestions: 5 tuyến vòng. Timeout riêng 30 giây; signal để hủy khi rời màn. */
  suggest: (body: SuggestionRequest, signal?: AbortSignal) =>
    api.post<SuggestionResponse>(`${ROUTES}/suggestions`, body, { timeout: SUGGESTION_TIMEOUT_MS, signal }),

  /** GET /routes/suggestions/{requestId}: xem lại đúng lần gợi ý, không sinh lại. Không phải của mình → 8005. */
  getSuggestion: (requestId: string) =>
    api.get<SuggestionResponse>(`${ROUTES}/suggestions/${encodeURIComponent(requestId)}`),

  /** GET /routes/{routeId}: một Feature GeoJSON. Không có → 8006. */
  getRoute: (routeId: string) => api.get<RouteFeature>(`${ROUTES}/${encodeURIComponent(routeId)}`),

  /** GET /routes/weather?latitude&longitude (app/api/weather.py). */
  weather: (latitude: number, longitude: number) =>
    api.get<WeatherSnapshot>(`${ROUTES}/weather`, { params: { latitude, longitude } }),
};
