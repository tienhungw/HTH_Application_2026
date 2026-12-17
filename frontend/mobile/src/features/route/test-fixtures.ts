import type { RouteFeature, SuggestionResponse } from './types';

/** CHỈ DÙNG TRONG TEST: dữ liệu giả đúng dạng SuggestionResponse / RouteFeature của route-service. */
export function fakeRoute(rank: number): RouteFeature {
  const lat = 20.94 + rank * 0.002;
  const lng = 105.7 + rank * 0.002;
  return {
    type: 'Feature',
    geometry: {
      type: 'LineString',
      coordinates: [
        [lng, lat],
        [lng + 0.01, lat],
        [lng + 0.01, lat + 0.01],
        [lng, lat + 0.01],
        [lng, lat],
      ],
    },
    properties: {
      routeId: `00000000-0000-0000-0000-00000000000${rank}`,
      rank,
      algorithm: 'A1',
      distanceM: 5000 + rank * 40,
      estimatedDurationSec: 1800 + rank * 30,
      estimatedCalories: rank === 5 ? null : 330 + rank,
      score: 0.9 - rank * 0.05,
      scoreBreakdown: {
        distanceMatch: { score: 0.92, weight: 0.3 },
        fewTurns: { score: 0.6, weight: 0.1 },
      },
      startPoint: { lat, lng },
      endPoint: { lat, lng },
      highlights: rank === 1 ? ['Sát quãng đường', 'Ít đường lớn', 'Nhiều đường đi bộ', 'Thứ tư bị cắt'] : ['Ít rẽ'],
    },
  };
}

export function fakeSuggestion(requestId = 'req-1'): SuggestionResponse {
  return {
    requestId,
    routeType: 'LOOP',
    goalType: 'DISTANCE',
    goalValue: 5000,
    targetDistanceM: 5000,
    assumedSpeedKmh: 10,
    scoringMode: 'RULE',
    weather: { source: 'OPENWEATHER', temperatureC: 24, description: 'Trời quang', aqi: 2, isDark: false },
    // server trả theo rank; xáo để kiểm tra app tự sắp
    routes: { type: 'FeatureCollection', features: [3, 1, 2, 5, 4].map(fakeRoute) },
  };
}
