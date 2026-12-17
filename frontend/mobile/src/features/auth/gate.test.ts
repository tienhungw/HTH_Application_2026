import { appEvents } from '@/lib/events';
import { useSession } from '@/stores/session';
import { resolveSessionRedirect } from './gate';

const withPhone = { phoneNumber: '+84912345678' };
const noPhone = { phoneNumber: undefined };

describe('điều hướng khởi động (resolveSessionRedirect)', () => {
  it('phoneNumber null → onboarding/phone (trước mọi bước khác)', () => {
    expect(resolveSessionRedirect({ status: 'needsOnboarding', account: noPhone, segments: [] })).toBe(
      '/(auth)/onboarding/phone',
    );
    expect(resolveSessionRedirect({ status: 'signedIn', account: noPhone, segments: ['(tabs)'] })).toBe(
      '/(auth)/onboarding/phone',
    );
    expect(
      resolveSessionRedirect({
        status: 'needsOnboarding',
        account: noPhone,
        segments: ['(auth)', 'onboarding', 'phone'],
      }),
    ).toBeNull();
  });

  it('onboardingCompleted false → onboarding/personal', () => {
    expect(resolveSessionRedirect({ status: 'needsOnboarding', account: withPhone, segments: [] })).toBe(
      '/(auth)/onboarding/personal',
    );
    // vừa nhập SĐT xong ở B0 → sang B1
    expect(
      resolveSessionRedirect({
        status: 'needsOnboarding',
        account: withPhone,
        segments: ['(auth)', 'onboarding', 'phone'],
      }),
    ).toBe('/(auth)/onboarding/personal');
  });

  it('đang trong B1–B3 thì để yên', () => {
    for (const step of ['personal', 'health', 'contacts']) {
      expect(
        resolveSessionRedirect({
          status: 'needsOnboarding',
          account: withPhone,
          segments: ['(auth)', 'onboarding', step],
        }),
      ).toBeNull();
    }
  });

  it('onboardingCompleted true → (tabs); riêng B4 được ở lại', () => {
    expect(resolveSessionRedirect({ status: 'signedIn', account: withPhone, segments: [] })).toBe('/(tabs)');
    expect(resolveSessionRedirect({ status: 'signedIn', account: withPhone, segments: ['(auth)', 'login'] })).toBe(
      '/(tabs)',
    );
    expect(
      resolveSessionRedirect({ status: 'signedIn', account: withPhone, segments: ['(auth)', 'onboarding', 'device'] }),
    ).toBeNull();
    expect(
      resolveSessionRedirect({ status: 'signedIn', account: withPhone, segments: ['account', 'device'] }),
    ).toBeNull();
  });

  it('chưa đăng nhập → welcome; không được vào onboarding', () => {
    expect(resolveSessionRedirect({ status: 'signedOut', account: null, segments: ['(tabs)'] })).toBe(
      '/(auth)/welcome',
    );
    expect(
      resolveSessionRedirect({ status: 'signedOut', account: null, segments: ['(auth)', 'onboarding', 'personal'] }),
    ).toBe('/(auth)/welcome');
    expect(resolveSessionRedirect({ status: 'signedOut', account: null, segments: ['(auth)', 'login'] })).toBeNull();
  });

  it('403 + 3003 (sự kiện onboardingRequired) → needsOnboarding → onboarding/personal', () => {
    useSession.setState({ status: 'signedIn', account: { id: 'a1', ...withPhone }, onboardingResets: 0 });
    appEvents.emit('onboardingRequired');
    const state = useSession.getState();
    expect(state.status).toBe('needsOnboarding');
    expect(state.onboardingResets).toBe(1);
    expect(resolveSessionRedirect({ status: state.status, account: state.account, segments: ['(tabs)'] })).toBe(
      '/(auth)/onboarding/personal',
    );
  });
});
