import { fireEvent, screen, waitFor } from '@testing-library/react-native';
import '@/lib/i18n';
import { renderWithQuery, WAIT } from '@/features/auth/test-utils';
import { fail, installFakeApi, ok, type FakeReply } from '@/lib/fake-api';
import { useLiveRun } from '@/stores/liveRun';
import { HrAlertOverlay } from './HrAlertOverlay';

const ACK = '/api/v1/runs/current/heart-rate-alerts/alert-42/acknowledge';
let reply: () => FakeReply;
let server: ReturnType<typeof installFakeApi>;

beforeEach(() => {
  useLiveRun.getState().reset();
  useLiveRun.setState({
    clockOffsetMs: 0,
    activeAlert: {
      alertId: 'alert-42',
      heartRate: 182,
      threshold: 175,
      attempt: 2,
      maxAttempts: 5,
      vibrateSeconds: 10,
      deadline: new Date(Date.now() + 9000).toISOString(),
    },
  });
  server = installFakeApi((req) => (req.url === ACK ? reply() : fail(404, 1004, '')));
});
afterEach(() => server.restore());

describe('HrAlertOverlay', () => {
  it('hiện đúng bpm, lời khuyên, đếm ngược; không hiện "Lần x/y" hay ngưỡng', async () => {
    reply = () => ok({ alertId: 'alert-42', outcome: 'ACKNOWLEDGED' });
    await renderWithQuery(<HrAlertOverlay />);
    expect(screen.getByTestId('hr-alert-bpm')).toHaveTextContent('182');
    expect(screen.getByTestId('hr-alert-message')).toHaveTextContent('Hãy giảm tốc độ hoặc chuyển sang đi bộ.');
    expect(screen.queryByTestId('hr-alert-attempt')).toBeNull();
    expect(screen.queryByText(/ngưỡng/)).toBeNull();
    expect(screen.getByText(/Xác nhận trong [89] giây/)).toBeTruthy();
  });

  it('bấm "Tôi ổn" → acknowledge đúng alertId rồi đóng', async () => {
    reply = () => ok({ alertId: 'alert-42', outcome: 'ACKNOWLEDGED', mutedUntil: '2026-11-23T06:02:00Z' });
    await renderWithQuery(<HrAlertOverlay />);
    await fireEvent.press(screen.getByTestId('hr-alert-ok'));
    await waitFor(() => expect(useLiveRun.getState().activeAlert).toBeNull(), WAIT);
    expect(server.sent.filter((r) => r.method === 'POST').map((r) => r.url)).toEqual([ACK]);
    expect(screen.queryByTestId('hr-alert')).toBeNull();
  });

  it('7010 (cảnh báo không còn) → đóng im lặng, không toast lỗi', async () => {
    reply = () => fail(409, 7010, 'Cảnh báo không còn');
    await renderWithQuery(<HrAlertOverlay />);
    await fireEvent.press(screen.getByTestId('hr-alert-ok'));
    await waitFor(() => expect(useLiveRun.getState().activeAlert).toBeNull(), WAIT);
    expect(screen.queryByText('Cảnh báo không còn')).toBeNull();
  });
});
