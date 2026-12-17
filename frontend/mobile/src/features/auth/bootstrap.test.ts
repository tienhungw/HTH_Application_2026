import { ApiError } from '@/lib/errors';
import { storage } from '@/lib/storage';
import { useSession } from '@/stores/session';
import { authApi } from './api';
import { bootstrapSession } from './hooks';
import { useAuthStore } from './store';

jest.mock('./social', () => ({ getSocialToken: jest.fn(), signOutSocial: jest.fn() }));
jest.mock('./api', () => ({ authApi: { me: jest.fn(), myProfile: jest.fn() } }));

const api = jest.mocked(authApi);
const account = { id: 'acc-1', email: 'an@example.com', profileCompleted: false };

beforeEach(async () => {
  jest.clearAllMocks();
  useSession.setState({ status: 'loading', account: null, notice: null });
  useAuthStore.getState().setBootError(false);
  await storage.clearTokens();
});

describe('bootstrapSession', () => {
  it('không có token → signedOut (gác chuyển về welcome), không gọi API', async () => {
    await bootstrapSession();
    expect(useSession.getState().status).toBe('signedOut');
    expect(api.me).not.toHaveBeenCalled();
  });

  it('có token, onboardingCompleted = false → needsOnboarding', async () => {
    await storage.setTokens({ accessToken: 'a', refreshToken: 'r' });
    api.me.mockResolvedValueOnce(account as never);
    api.myProfile.mockResolvedValueOnce({ onboardingCompleted: false } as never);
    await bootstrapSession();
    expect(useSession.getState().status).toBe('needsOnboarding');
  });

  it('có token, đã onboarding → signedIn', async () => {
    await storage.setTokens({ accessToken: 'a', refreshToken: 'r' });
    api.me.mockResolvedValueOnce(account as never);
    api.myProfile.mockResolvedValueOnce({ onboardingCompleted: true } as never);
    await bootstrapSession();
    expect(useSession.getState().status).toBe('signedIn');
  });

  it('lỗi mạng → bootError, giữ token, không đăng xuất', async () => {
    await storage.setTokens({ accessToken: 'a', refreshToken: 'r' });
    api.me.mockRejectedValueOnce(new ApiError({ httpStatus: 0, code: 'NETWORK', message: 'offline' }));
    await bootstrapSession();
    expect(useAuthStore.getState().bootError).toBe(true);
    expect(useSession.getState().status).toBe('loading');
    expect(storage.getRefreshToken()).toBe('r');
  });
});
