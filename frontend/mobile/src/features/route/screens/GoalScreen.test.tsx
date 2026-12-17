import { act, screen, waitFor } from '@testing-library/react-native';
import { AppState } from 'react-native';
import '@/lib/i18n';
import { toast } from '@/components/ui';
import { renderWithQuery, WAIT } from '@/features/auth/test-utils';
import { fail, installFakeApi, ok } from '@/lib/fake-api';
import { GoalScreen } from './GoalScreen';

jest.mock('expo-router', () => {
  const React = jest.requireActual<typeof import('react')>('react');
  return {
    router: { push: jest.fn(), replace: jest.fn(), back: jest.fn(), canGoBack: jest.fn(() => true) },
    useLocalSearchParams: () => ({}),
    // màn luôn "đang hiển thị" trong test
    useFocusEffect: (cb: () => void | (() => void)) => React.useEffect(cb, [cb]),
  };
});
// làm mới nhanh để test không phải chờ 10 giây
jest.mock('@/features/device/types', () => ({
  ...jest.requireActual<typeof import('@/features/device/types')>('@/features/device/types'),
  DEVICE_POLL_MS: 100,
}));

let online = false;
let gpsReady = false;
let server: ReturnType<typeof installFakeApi>;

beforeEach(() => {
  online = false;
  gpsReady = false;
  toast.hide();
  AppState.currentState = 'active';
  server = installFakeApi((req) => {
    if (req.url === '/api/v1/devices/me') {
      return ok({
        deviceId: 'd1',
        deviceCode: 'hth-246f28abcdef',
        connectionStatus: online ? 'ONLINE' : 'OFFLINE',
        pairedAccountCount: 1,
        maxPairings: 3,
      });
    }
    if (req.url === '/api/v1/devices/me/latest') {
      return ok({ deviceCode: 'hth-246f28abcdef', connectionStatus: 'ONLINE', gpsReady, heartRateReady: true });
    }
    return fail(404, 1004, 'not found');
  });
});

afterEach(() => server.restore());

describe('GoalScreen (E1)', () => {
  it('hộp thoại thiết bị tự đóng và báo khi thiết bị sẵn sàng, không mở lại khi mất kết nối', async () => {
    await renderWithQuery(<GoalScreen />);
    expect(await screen.findByTestId('goal-device-dialog', undefined, WAIT)).toBeTruthy();

    online = true; // online nhưng chưa có GPS: chưa chạy được, hộp thoại vẫn còn
    await act(() => new Promise((r) => setTimeout(r, 500)));
    expect(screen.getByTestId('goal-device-dialog')).toBeTruthy();

    gpsReady = true;
    await waitFor(() => expect(screen.queryByTestId('goal-device-dialog')).toBeNull(), WAIT);
    expect(toast.current()?.message).toBe('Thiết bị đã kết nối');

    online = false;
    await act(() => new Promise((r) => setTimeout(r, 500)));
    expect(screen.queryByTestId('goal-device-dialog')).toBeNull();
  });
});
