import { screen } from '@testing-library/react-native';
import '@/lib/i18n';
import { renderWithQuery } from '@/features/auth/test-utils';
import { useLiveRun } from '@/stores/liveRun';
import type { RunSummary } from '@/types/run';
import { RunSummaryScreen } from './RunSummaryScreen';

jest.mock('expo-router', () => ({
  router: { push: jest.fn(), replace: jest.fn() },
  useLocalSearchParams: () => ({ runId: 'run-1' }),
  useFocusEffect: jest.fn(),
}));

const summary = (patch: Partial<RunSummary> = {}): RunSummary => ({
  id: 'run-1',
  status: 'FINISHED',
  finishReason: 'MANUAL',
  counted: true,
  startedAt: '2026-11-23T23:05:00Z',
  finishedAt: '2026-11-23T23:37:00Z',
  activeDurationSeconds: 1902,
  distanceMeters: 5120,
  averagePaceSecondsPerKm: 371,
  calories: 342,
  averageHeartRate: 151,
  maxHeartRate: 178,
  completionRatio: 1,
  integrityStatus: 'CLEAN',
  ...patch,
});

const show = async (s: RunSummary) => {
  useLiveRun.getState().reset();
  useLiveRun.getState().setSummary(s);
  await renderWithQuery(<RunSummaryScreen />);
};

describe('RunSummaryScreen (E6)', () => {
  it('counted: cúp, nhịp tim TB / cao nhất, % hoàn thành; store được reset', async () => {
    await show(summary());
    expect(screen.getByTestId('summary-trophy')).toBeTruthy();
    expect(screen.getByTestId('summary-avg-hr')).toHaveTextContent(/151/);
    expect(screen.getByTestId('summary-max-hr')).toHaveTextContent(/178/);
    expect(screen.getByTestId('summary-completion')).toHaveTextContent('Hoàn thành 100% tuyến');
    expect(useLiveRun.getState().summary).toBeNull();
  });

  it('counted false → không cúp, có dòng giải thích', async () => {
    await show(summary({ counted: false, distanceMeters: 80 }));
    expect(screen.queryByTestId('summary-trophy')).toBeNull();
    expect(screen.getByTestId('summary-not-counted')).toHaveTextContent(
      'Buổi chạy quá ngắn nên chưa được tính thành tích.',
    );
  });

  it('SUSPECTED → thẻ "Buổi chạy đang được xem xét"', async () => {
    await show(summary({ integrityStatus: 'SUSPECTED' }));
    expect(screen.getByTestId('summary-suspected')).toHaveTextContent('Buổi chạy đang được xem xét');
  });

  it('CONFIRMED_CHEAT → "Không được tính thành tích" + lý do, không cúp', async () => {
    await show(summary({ integrityStatus: 'CONFIRMED_CHEAT', integrityReasons: ['UNREALISTIC_PACE'] }));
    expect(screen.getByTestId('summary-cheat')).toHaveTextContent(/Không được tính thành tích/);
    expect(screen.getByTestId('summary-cheat')).toHaveTextContent(/Nhịp độ không thực tế/);
    expect(screen.queryByTestId('summary-trophy')).toBeNull();
  });

  it('AUTO_ARRIVED / AUTO_ABANDONED → dòng giải thích', async () => {
    await show(summary({ finishReason: 'AUTO_ARRIVED' }));
    expect(screen.getByTestId('summary-auto-arrived')).toBeTruthy();
    await show(summary({ finishReason: 'AUTO_ABANDONED' }));
    expect(screen.getByTestId('summary-auto-abandoned')).toBeTruthy();
  });

  it('nhịp tim null → "--"', async () => {
    await show(summary({ averageHeartRate: undefined, maxHeartRate: undefined }));
    expect(screen.getByTestId('summary-avg-hr')).toHaveTextContent(/--/);
  });
});
