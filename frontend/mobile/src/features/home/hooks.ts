import { useQuery } from '@tanstack/react-query';
import { homeApi } from './api';

/** Khóa ['home', ...]: E6 (kết thúc buổi chạy) làm mới cả nhóm này. */
export const homeKeys = {
  all: ['home'] as const,
  summary: ['home', 'summary'] as const,
  highlights: ['home', 'highlights'] as const,
};

export function useHomeSummary() {
  return useQuery({ queryKey: homeKeys.summary, queryFn: homeApi.summary });
}

export function useEventHighlights() {
  return useQuery({ queryKey: homeKeys.highlights, queryFn: () => homeApi.highlights(5) });
}
