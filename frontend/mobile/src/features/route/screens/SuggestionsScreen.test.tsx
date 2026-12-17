import { fireEvent, screen, waitFor } from '@testing-library/react-native';
import { router } from 'expo-router';
import '@/lib/i18n';
import { renderWithQuery, WAIT } from '@/features/auth/test-utils';
import { NETWORK_DOWN, fail, installFakeApi, ok, type FakeReply } from '@/lib/fake-api';
import { fakeSuggestion } from '../test-fixtures';
import { useRouteStore } from '../store';
import { SuggestionsScreen } from './SuggestionsScreen';

let mockParams: Record<string, string> = {};
jest.mock('expo-router', () => ({
  router: {
    push: jest.fn(),
    replace: jest.fn(),
    back: jest.fn(),
    dismissTo: jest.fn(),
    canDismiss: jest.fn(() => true),
    canGoBack: jest.fn(() => true),
    setParams: jest.fn(),
  },
  useLocalSearchParams: () => mockParams,
  useFocusEffect: jest.fn(),
}));

const SUGGEST = '/api/v1/routes/suggestions';
let suggestReply: () => FakeReply | typeof NETWORK_DOWN | Promise<FakeReply>;
let server: ReturnType<typeof installFakeApi>;

beforeEach(() => {
  jest.clearAllMocks();
  useRouteStore.getState().clear();
  mockParams = { goalType: 'DISTANCE', goalValue: '5000', latitude: '20.9365631', longitude: '105.7014037' };
  suggestReply = () => ok(fakeSuggestion());
  server = installFakeApi((req) => {
    if (req.url === SUGGEST && req.method === 'POST') {
      return suggestReply();
    }
    if (req.url === `${SUGGEST}/req-1`) {
      return ok(fakeSuggestion());
    }
    if (req.url === '/api/v1/users/me') {
      return ok({ userId: 'u1', dateOfBirth: '2000-05-20', health: { weightKg: 64, gender: 'MALE' } });
    }
    return fail(404, 1004, 'not found');
  });
});

afterEach(() => server.restore());

const selected = (rank: number) => screen.getByTestId(`route-card-${rank}`).props.accessibilityState?.selected;

describe('SuggestionsScreen (E3)', () => {
  it('đang tải hiện skeleton; xong hiện 5 thẻ theo rank, thẻ 1 có "Đề xuất"', async () => {
    let release: () => void = () => undefined;
    const held = new Promise<FakeReply>((resolve) => {
      release = () => resolve(ok(fakeSuggestion()));
    });
    suggestReply = () => held;
    await renderWithQuery(<SuggestionsScreen />);
    expect(screen.getByTestId('suggestions-loading')).toBeTruthy();
    expect(screen.getAllByTestId('suggestions-skeleton-card')).toHaveLength(3);
    expect(screen.getByText('Đang tìm tuyến phù hợp…')).toBeTruthy();
    expect(screen.getByText('Đang tìm tuyến · 5,0 km')).toBeTruthy(); // chưa biết số tuyến
    release();

    expect(await screen.findByTestId('route-card-1', undefined, WAIT)).toBeTruthy();
    expect(screen.getByText('5 tuyến vòng · 5,0 km')).toBeTruthy();
    for (const rank of [1, 2, 3, 4, 5]) {
      expect(screen.getByTestId(`route-card-${rank}`)).toBeTruthy();
    }
    expect(screen.getAllByTestId('route-recommended')).toHaveLength(1);
    expect(screen.getByTestId('route-card-1')).toHaveTextContent(/Đề xuất/);
    // tối đa 3 highlights
    expect(screen.queryByText('Thứ tư bị cắt')).toBeNull();
    // body đúng: mét, LOOP
    expect(server.sent.find((r) => r.url === SUGGEST)?.data).toEqual({
      goalType: 'DISTANCE',
      goalValue: 5000,
      latitude: 20.9365631,
      longitude: 105.7014037,
      routeType: 'LOOP',
    });
    expect(useRouteStore.getState().requestId).toBe('req-1');
    expect(router.setParams).toHaveBeenCalledWith({ requestId: 'req-1' });
  });

  it('chỉ tìm được 2 tuyến → tiêu đề ghi 2 tuyến', async () => {
    const two = fakeSuggestion();
    two.routes.features = two.routes.features.slice(0, 2);
    suggestReply = () => ok(two);
    await renderWithQuery(<SuggestionsScreen />);
    expect(await screen.findByText('2 tuyến vòng · 5,0 km', undefined, WAIT)).toBeTruthy();
  });

  it.each([
    ['8002', () => fail(422, 8002, 'none')],
    ['danh sách rỗng', () => ok({ ...fakeSuggestion(), routes: { type: 'FeatureCollection', features: [] } })],
  ])('không có tuyến (%s) → báo lỗi, tiêu đề không ghi số tuyến', async (_name, reply) => {
    suggestReply = reply;
    await renderWithQuery(<SuggestionsScreen />);
    expect(await screen.findByText('Chưa tìm được tuyến', undefined, WAIT)).toBeTruthy();
    expect(screen.getByText('Gợi ý tuyến · 5,0 km')).toBeTruthy();
    expect(screen.queryByText(/tuyến vòng/)).toBeNull();
  });

  it('bấm thẻ đổi tuyến được chọn; bấm lại thẻ đang chọn → E4', async () => {
    await renderWithQuery(<SuggestionsScreen />);
    await screen.findByTestId('route-card-1', undefined, WAIT);
    expect(selected(1)).toBe(true);
    await fireEvent.press(screen.getByTestId('route-card-3'));
    expect(selected(3)).toBe(true);
    expect(selected(1)).toBe(false);
    await fireEvent.press(screen.getByTestId('route-card-3'));
    expect(router.push).toHaveBeenCalledWith({
      pathname: '/run/route/[routeId]',
      params: { routeId: '00000000-0000-0000-0000-000000000003' },
    });
  });

  it('mở lại bằng requestId → GET, không sinh lại', async () => {
    mockParams = { ...mockParams, requestId: 'req-1' };
    await renderWithQuery(<SuggestionsScreen />);
    await screen.findByTestId('route-card-1', undefined, WAIT);
    expect(server.sent.some((r) => r.url === SUGGEST && r.method === 'POST')).toBe(false);
    expect(server.sent.some((r) => r.url === `${SUGGEST}/req-1`)).toBe(true);
  });

  it('8001 → báo ngoài khu vực, nút "Chọn lại điểm" về E1', async () => {
    suggestReply = () => fail(422, 8001, 'out');
    await renderWithQuery(<SuggestionsScreen />);
    expect(await screen.findByText('Vị trí này nằm ngoài khu vực có bản đồ (Hà Nội)', undefined, WAIT)).toBeTruthy();
    await fireEvent.press(screen.getByTestId('suggestions-error-action'));
    expect(router.dismissTo).toHaveBeenCalledWith({ pathname: '/run/goal', params: {} });
  });

  it('mất mạng → màn lỗi có Thử lại; thử lại được', async () => {
    suggestReply = () => NETWORK_DOWN;
    await renderWithQuery(<SuggestionsScreen />);
    expect(await screen.findByText('Mất kết nối', undefined, WAIT)).toBeTruthy();
    suggestReply = () => ok(fakeSuggestion());
    await fireEvent.press(screen.getByTestId('suggestions-error-action'));
    expect(await screen.findByTestId('route-card-1', undefined, WAIT)).toBeTruthy();
  });

  it('8008 → "Hệ thống đang bận" + Thử lại', async () => {
    suggestReply = () => fail(503, 8008, 'busy');
    await renderWithQuery(<SuggestionsScreen />);
    expect(await screen.findByText('Hệ thống đang bận', undefined, WAIT)).toBeTruthy();
    await waitFor(() => expect(screen.getByTestId('suggestions-error-action')).toHaveTextContent('Thử lại'), WAIT);
  });
});
