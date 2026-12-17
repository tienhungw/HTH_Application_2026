import { AppState } from 'react-native';
import { act, fireEvent, screen, waitFor } from '@testing-library/react-native';
import { router } from 'expo-router';
import '@/lib/i18n';
import { renderWithQuery, WAIT } from '@/features/auth/test-utils';
import { fail, installFakeApi, ok, type FakeReply } from '@/lib/fake-api';
import type { MessageHandler, StompConnection, StompState } from '@/lib/stomp';
import { useLiveRun } from '@/stores/liveRun';
import { LiveRunScreen } from './LiveRunScreen';

jest.mock('expo-router', () => {
  const React = jest.requireActual<typeof import('react')>('react');
  return {
    router: { push: jest.fn(), replace: jest.fn(), back: jest.fn() },
    useLocalSearchParams: () => ({}),
    // màn luôn "đang hiển thị" trong test
    useFocusEffect: (cb: () => void | (() => void)) => React.useEffect(cb, [cb]),
  };
});

/** Kết nối STOMP giả: test tự đẩy bản tin vào kênh. */
const channels = new Map<string, MessageHandler>();
const fakeConnection = (): StompConnection => ({
  connect: jest.fn(),
  disconnect: jest.fn(),
  subscribe: (destination, handler) => {
    channels.set(destination, handler);
    return () => channels.delete(destination);
  },
  publish: jest.fn(),
  onStateChange: () => () => undefined,
  getState: (): StompState => 'connected',
});
const push = (destination: string, body: unknown) =>
  act(() => {
    channels.get(destination)?.(body, JSON.stringify(body));
  });

const SESSION = (status: 'RUNNING' | 'PAUSED') => ({
  id: 'run-1',
  status,
  routeId: 'route-1',
  routeGeometry: {
    type: 'LineString',
    coordinates: [
      [105.7, 20.9],
      [105.71, 20.91],
    ],
  },
  track: [],
  live: {
    runId: 'run-1',
    status,
    distanceMeters: 1200,
    activeDurationSeconds: 420,
    calories: 80,
    heartRate: 150,
    heartRateThreshold: 175,
    deviceConnected: true,
    alertPhase: 'MONITORING',
    serverTime: new Date().toISOString(),
  },
});

let status: 'RUNNING' | 'PAUSED' = 'RUNNING';
let server: ReturnType<typeof installFakeApi>;
const patches = () => server.sent.filter((r) => r.method === 'PATCH').map((r) => r.data);

// Jest: AppState.currentState là hàm giả; E5 chỉ mở socket khi app ở foreground
beforeAll(() => {
  Object.defineProperty(AppState, 'currentState', { value: 'active', configurable: true });
});

beforeEach(() => {
  jest.clearAllMocks();
  channels.clear();
  useLiveRun.getState().reset();
  status = 'RUNNING';
  server = installFakeApi((req): FakeReply => {
    if (req.url === '/api/v1/runs/current' && req.method === 'GET') {
      return ok(SESSION(status));
    }
    if (req.url === '/api/v1/runs/current' && req.method === 'PATCH') {
      const action = (req.data as { action: string }).action;
      if (action === 'DISCARD' || action === 'FINISH') {
        return ok({ id: 'run-1', status: action === 'DISCARD' ? 'DISCARDED' : 'FINISHED', counted: true });
      }
      return ok(SESSION(action === 'PAUSE' ? 'PAUSED' : 'RUNNING'));
    }
    return fail(404, 1004, '');
  });
});
afterEach(() => server.restore());

const renderLive = async () => {
  await renderWithQuery(<LiveRunScreen socketFactory={fakeConnection} />);
  await waitFor(() => expect(channels.has('/user/queue/run-events')).toBe(true), WAIT);
};

describe('LiveRunScreen (E5)', () => {
  it('đồng bộ GET /runs/current rồi mới mở socket; RUNNING hiện "Đang chạy" và nút Tạm dừng', async () => {
    await renderLive();
    expect(screen.getByTestId('live-status-running')).toHaveTextContent(/Đang chạy/);
    expect(screen.getByTestId('live-pause')).toBeTruthy();
    expect(screen.getByTestId('live-hr')).toHaveTextContent('150');
  });

  it('PAUSED → pill "Đã tạm dừng" và nút "Tiếp tục"', async () => {
    status = 'PAUSED';
    await renderLive();
    expect(screen.getByTestId('live-status-paused')).toHaveTextContent(/Đã tạm dừng/);
    expect(screen.getByTestId('live-resume')).toHaveTextContent(/Tiếp tục/);
  });

  it('"Sắp tới đích" chỉ hiện khi đã chạy gần hết tuyến, không hiện lúc xuất phát tuyến vòng', async () => {
    await renderLive();
    const live = SESSION('RUNNING').live;
    await push('/user/queue/run-live', { ...live, progress: 0.02, remainingMeters: 2090, distanceToFinishMeters: 45 });
    expect(screen.getByTestId('live-progress')).toHaveTextContent(/Còn 2,09 km/);
    await push('/user/queue/run-live', { ...live, progress: 0.94, remainingMeters: 130, distanceToFinishMeters: 120 });
    expect(screen.getByTestId('live-progress')).toHaveTextContent(/Sắp tới đích/);
    await push('/user/queue/run-live', { ...live, progress: 1, remainingMeters: 0, distanceToFinishMeters: 350 });
    expect(screen.getByTestId('live-progress')).toHaveTextContent(/Còn cách đích 0,35 km/);
  });

  it('bản tin run-live cập nhật số liệu; DEVICE_DISCONNECTED đổi thanh thiết bị', async () => {
    await renderLive();
    await push('/user/queue/run-live', { ...SESSION('RUNNING').live, heartRate: 168, distanceMeters: 2500 });
    expect(screen.getByTestId('live-hr')).toHaveTextContent('168');
    await push('/user/queue/run-events', {
      type: 'DEVICE_DISCONNECTED',
      runId: 'run-1',
      data: { deviceConnected: false },
    });
    expect(screen.getByTestId('device-link-lost')).toHaveTextContent(/Mất kết nối thiết bị/);
  });

  it('nhận RUN_FINISHED → chuyển sang E6', async () => {
    await renderLive();
    await push('/user/queue/run-events', {
      type: 'RUN_FINISHED',
      runId: 'run-1',
      status: 'FINISHED',
      data: { id: 'run-1', counted: true, finishReason: 'AUTO_ARRIVED' },
    });
    expect(router.replace).toHaveBeenCalledWith({ pathname: '/run/summary/[runId]', params: { runId: 'run-1' } });
    expect(useLiveRun.getState().summary).toMatchObject({ finishReason: 'AUTO_ARRIVED' });
  });

  it('nút Kết thúc phải GIỮ mới mở FinishSheet', async () => {
    await renderLive();
    await fireEvent.press(screen.getByTestId('live-finish'));
    expect(screen.queryByTestId('finish-save')).toBeNull();
    await fireEvent(screen.getByTestId('live-finish'), 'pressIn');
    await act(() => new Promise((r) => setTimeout(r, 1100)));
    expect(await screen.findByTestId('finish-save', undefined, WAIT)).toBeTruthy();
  });

  it('Hủy buổi chạy phải qua Dialog xác nhận rồi mới gửi DISCARD', async () => {
    await renderLive();
    await fireEvent(screen.getByTestId('live-finish'), 'pressIn');
    await act(() => new Promise((r) => setTimeout(r, 1100)));
    await fireEvent.press(await screen.findByTestId('finish-discard', undefined, WAIT));
    expect(patches()).toEqual([]);
    expect(screen.getByText('Hủy buổi chạy?')).toBeTruthy();
    await fireEvent.press(screen.getAllByText('Hủy buổi chạy').at(-1) as never);
    await waitFor(() => expect(patches()).toEqual([{ action: 'DISCARD' }]), WAIT);
    await waitFor(() => expect(router.replace).toHaveBeenCalledWith('/(tabs)'), WAIT);
  });

  it('Tạm dừng → PATCH PAUSE → pill vàng', async () => {
    await renderLive();
    await fireEvent.press(screen.getByTestId('live-pause'));
    await waitFor(() => expect(screen.getByTestId('live-status-paused')).toBeTruthy(), WAIT);
    expect(patches()).toEqual([{ action: 'PAUSE' }]);
  });
});
