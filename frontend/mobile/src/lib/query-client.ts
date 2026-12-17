import { QueryClient } from '@tanstack/react-query';
import { isApiError } from './errors';

/**
 * TanStack Query: không thử lại lỗi 4xx (sai dữ liệu / quyền / không tìm thấy: kết quả sẽ như cũ); lỗi mạng và 5xx thử
 * lại tối đa 2 lần. Dữ liệu coi là mới trong 30 giây.
 */
export const MAX_RETRIES = 2;

export function shouldRetry(failureCount: number, error: unknown): boolean {
  if (isApiError(error) && error.isClientError) {
    return false;
  }
  return failureCount < MAX_RETRIES;
}

export function createQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: { retry: shouldRetry, staleTime: 30_000 },
      mutations: { retry: false },
    },
  });
}

export const queryClient = createQueryClient();
