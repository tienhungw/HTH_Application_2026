import type { ReactElement } from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, render } from '@testing-library/react-native';
import { ApiError } from '@/lib/errors';

// Hook tự đặt gcTime hữu hạn (useSuggestion: 1 giờ) để lại bộ hẹn giờ khiến Jest không thoát: xóa cache sau mỗi test
const clients: QueryClient[] = [];
afterEach(async () => {
  await cleanup(); // gỡ màn trước: gỡ sau khi xóa cache thì query lại hẹn giờ
  clients.splice(0).forEach((client) => client.clear());
});

/** Render màn trong QueryClientProvider riêng (mutation không retry). Chỉ dùng trong test. */
export function renderWithQuery(ui: ReactElement) {
  const client = new QueryClient({
    defaultOptions: { mutations: { retry: false, gcTime: Infinity }, queries: { retry: false, gcTime: Infinity } },
  });
  clients.push(client);
  return render(<QueryClientProvider client={client}>{ui}</QueryClientProvider>);
}

/** Màn có nhiều bước async (validate, mutation): chờ lâu hơn mặc định 1 s khi chạy cả bộ test. */
export const WAIT = { timeout: 5000 };

export const apiError = (code: number, message: string, fieldErrors?: Record<string, string>) =>
  new ApiError({ httpStatus: 400, code, message, fieldErrors });
