import { fireEvent, screen, waitFor } from '@testing-library/react-native';
import { router } from 'expo-router';
import '@/lib/i18n';
import { renderWithQuery, WAIT } from '@/features/auth/test-utils';
import { fail, installFakeApi, ok, type FakeReply } from '@/lib/fake-api';
import { fakeRoute } from '../test-fixtures';
import { RouteDetailScreen } from './RouteDetailScreen';

const ROUTE_ID = '00000000-0000-0000-0000-000000000001';
jest.mock('expo-router', () => ({
  router: { push: jest.fn(), replace: jest.fn(), back: jest.fn(), canGoBack: jest.fn(() => true) },
  useLocalSearchParams: () => ({ routeId: '00000000-0000-0000-0000-000000000001' }),
  useFocusEffect: jest.fn(),
}));

let device: unknown = null;
let latest: FakeReply = fail(404, 6009, 'no data');
let routeReply: FakeReply = ok(fakeRoute(1));
let server: ReturnType<typeof installFakeApi>;

beforeEach(() => {
  jest.clearAllMocks();
  device = null;
  latest = fail(404, 6009, 'no data');
  routeReply = ok(fakeRoute(1));
  server = installFakeApi((req) => {
    if (req.url === `/api/v1/routes/${ROUTE_ID}`) {
      return routeReply;
    }
    if (req.url === '/api/v1/devices/me') {
      return ok(device);
    }
    if (req.url === '/api/v1/devices/me/latest') {
      return latest;
    }
    return fail(404, 1004, 'not found');
  });
});

afterEach(() => server.restore());

const startDisabled = () => screen.getByTestId('route-start').props.accessibilityState?.disabled === true;

describe('RouteDetailScreen (E4)', () => {
  it('thiết bị chưa kết nối → "Bắt đầu chạy" bị khóa và có dòng lý do + link D1', async () => {
    await renderWithQuery(<RouteDetailScreen />);
    expect(await screen.findByTestId('route-start-reason', undefined, WAIT)).toHaveTextContent(
      /Kết nối thiết bị để bắt đầu/,
    );
    expect(startDisabled()).toBe(true);
    await fireEvent.press(screen.getByTestId('route-start-device'));
    expect(router.push).toHaveBeenCalledWith('/account/device');
  });

  it('thiết bị sẵn sàng (online + gpsReady) → nút bật, không có lý do', async () => {
    device = {
      deviceId: 'd1',
      deviceCode: 'hth-246f28abcdef',
      connectionStatus: 'ONLINE',
      pairedAccountCount: 1,
      maxPairings: 3,
    };
    latest = ok({ deviceCode: 'hth-246f28abcdef', connectionStatus: 'ONLINE', gpsReady: true, heartRateReady: true });
    await renderWithQuery(<RouteDetailScreen />);
    await waitFor(() => expect(startDisabled()).toBe(false), WAIT);
    expect(screen.queryByTestId('route-start-reason')).toBeNull();
  });

  it('mở bằng routeId: số liệu, "Vì sao tuyến này" theo nhãn tiếng Việt', async () => {
    await renderWithQuery(<RouteDetailScreen />);
    expect(await screen.findByTestId('kpi-distance', undefined, WAIT)).toBeTruthy();
    expect(screen.getByTestId('kpi-duration')).toBeTruthy();
    expect(screen.getByText('Sát quãng đường')).toBeTruthy();
    expect(screen.getByText('Ít rẽ')).toBeTruthy();
  });

  it('8006 → "Tuyến không còn tồn tại", về E1', async () => {
    routeReply = fail(404, 8006, 'not found');
    await renderWithQuery(<RouteDetailScreen />);
    expect(await screen.findByText('Tuyến không còn tồn tại', undefined, WAIT)).toBeTruthy();
    await fireEvent.press(screen.getByTestId('route-detail-error-action'));
    expect(router.replace).toHaveBeenCalledWith({ pathname: '/run/goal', params: {} });
  });
});
