import { act, fireEvent, screen, waitFor } from '@testing-library/react-native';
import '@/lib/i18n';
import { renderWithQuery, WAIT } from '@/features/auth/test-utils';
import { fail, installFakeApi, ok, type FakeReply } from '@/lib/fake-api';
import { useLiveRun } from '@/stores/liveRun';
import { SosQuickButton } from './SosQuickButton';

const mockLocate = jest.fn();
jest.mock('@/hooks/useCurrentLocation', () => ({
  ...jest.requireActual('@/hooks/useCurrentLocation'),
  locateOnce: (...args: unknown[]) => mockLocate(...args),
}));

const ALERT = {
  id: 'sos-1',
  status: 'ACTIVE',
  createdAt: '2026-12-03T10:00:00Z',
  deliveries: [{ channel: 'SMS', recipient: '09******12', status: 'SENT', followUp: false }],
};

let sosReply: FakeReply;
let alertsCalls = 0;
// Social tạo cảnh báo qua Kafka: mấy lần GET đầu có thể chưa thấy
let alertVisibleFrom = 1;
let server: ReturnType<typeof installFakeApi>;
const sosPosts = () => server.sent.filter((r) => r.method === 'POST' && r.url === '/api/v1/runs/sos');

beforeEach(() => {
  useLiveRun.getState().reset();
  mockLocate.mockResolvedValue({ status: 'ready', position: { lat: 21.0285, lng: 105.8542 } });
  sosReply = ok({ sosId: 'sos-1', duplicate: false, locationSource: 'PHONE' });
  alertsCalls = 0;
  alertVisibleFrom = 1;
  server = installFakeApi((req): FakeReply => {
    if (req.url === '/api/v1/runs/sos' && req.method === 'POST') {
      return sosReply;
    }
    if (req.url === '/api/v1/sos/alerts' && req.method === 'GET') {
      alertsCalls += 1;
      const items = alertsCalls >= alertVisibleFrom ? [ALERT] : [];
      return ok({ items, page: 0, size: 20, totalElements: items.length, totalPages: 1 });
    }
    return fail(404, 1004, '');
  });
});
afterEach(() => server.restore());

const hold = async () => {
  await fireEvent(screen.getByTestId('sos-quick'), 'pressIn');
  await act(() => new Promise((r) => setTimeout(r, 2100)));
};

describe('SosQuickButton (SOS khi chưa chạy, header E1)', () => {
  it('chạm nhanh không gửi; phải giữ đủ 2 giây', async () => {
    await renderWithQuery(<SosQuickButton />);
    await fireEvent.press(screen.getByTestId('sos-quick'));
    await act(() => new Promise((r) => setTimeout(r, 300)));
    expect(sosPosts()).toHaveLength(0);
  });

  it('giữ 2 giây → POST /runs/sos kèm vị trí điện thoại → mở sheet SOS của tôi; không đụng banner buổi chạy', async () => {
    await renderWithQuery(<SosQuickButton />);
    await hold();

    await waitFor(() => expect(sosPosts()).toHaveLength(1), WAIT);
    expect(sosPosts()[0].data).toEqual({ latitude: 21.0285, longitude: 105.8542 });
    expect(await screen.findByTestId('sos-sheet', undefined, WAIT)).toBeTruthy();
    expect(await screen.findByText('Tôi đã an toàn', undefined, WAIT)).toBeTruthy();
    expect(useLiveRun.getState().sos).toBeFalsy();
  });

  it('cảnh báo chưa kịp tạo (Kafka) → "Đang gửi tới người nhận…", tự gọi lại tới khi có kết quả gửi', async () => {
    alertVisibleFrom = 2;
    await renderWithQuery(<SosQuickButton />);
    await hold();

    expect(await screen.findByText('Đang gửi tới người nhận…', undefined, WAIT)).toBeTruthy();
    expect(screen.queryByText('Không có SOS nào đang mở')).toBeNull();
    expect(await screen.findByTestId('sos-delivery-0', undefined, { timeout: 10000 })).toBeTruthy();
    expect(alertsCalls).toBeGreaterThanOrEqual(2);
    // giữ 2 giây + một vòng gọi lại 2 giây: vượt mức 5 giây mặc định của jest khi chạy cả bộ
  }, 15000);

  it('không lấy được vị trí vẫn gửi SOS (không kèm tọa độ)', async () => {
    mockLocate.mockResolvedValue({ status: 'denied', position: null });
    await renderWithQuery(<SosQuickButton />);
    await hold();

    await waitFor(() => expect(sosPosts()).toHaveLength(1), WAIT);
    expect(sosPosts()[0].data ?? {}).toEqual({});
  });

  it('lỗi server: không mở sheet', async () => {
    sosReply = fail(500, 9999, 'Lỗi hệ thống');
    await renderWithQuery(<SosQuickButton />);
    await hold();

    await waitFor(() => expect(sosPosts()).toHaveLength(1), WAIT);
    await act(() => new Promise((r) => setTimeout(r, 200)));
    expect(screen.queryByTestId('sos-sheet')).toBeNull();
  });
});
