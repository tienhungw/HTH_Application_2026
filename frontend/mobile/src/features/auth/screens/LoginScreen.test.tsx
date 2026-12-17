import { fireEvent, screen, waitFor } from '@testing-library/react-native';
import { router } from 'expo-router';
import '@/lib/i18n';
import { authApi } from '../api';
import { apiError, renderWithQuery, WAIT } from '../test-utils';
import { LoginScreen } from './LoginScreen';

jest.mock('expo-router', () => ({ router: { push: jest.fn(), replace: jest.fn(), back: jest.fn() } }));
jest.mock('../social', () => ({ getSocialToken: jest.fn(), signOutSocial: jest.fn() }));
jest.mock('../api', () => ({
  authApi: { login: jest.fn(), resendOtp: jest.fn(), myProfile: jest.fn(), social: jest.fn() },
}));

const api = jest.mocked(authApi);

async function fill(identifier: string, password: string) {
  await fireEvent.changeText(screen.getByTestId('login-identifier'), identifier);
  await fireEvent(screen.getByTestId('login-identifier'), 'blur');
  await fireEvent.changeText(screen.getByTestId('login-password'), password);
  await fireEvent(screen.getByTestId('login-password'), 'blur');
}

const isDisabled = () => screen.getByTestId('login-submit').props.accessibilityState?.disabled === true;

beforeEach(() => jest.clearAllMocks());

describe('LoginScreen (A2)', () => {
  it('ô trống → nút Đăng nhập bị khóa', async () => {
    await renderWithQuery(<LoginScreen />);
    expect(isDisabled()).toBe(true);
  });

  it('2003 → hiện thông báo dưới form', async () => {
    api.login.mockRejectedValueOnce(apiError(2003, 'Email/số điện thoại hoặc mật khẩu không đúng'));
    await renderWithQuery(<LoginScreen />);
    await fill('an@example.com', 'Sai12345');
    await waitFor(() => expect(isDisabled()).toBe(false), WAIT);
    await fireEvent.press(screen.getByTestId('login-submit'));
    expect(await screen.findByTestId('form-error', undefined, WAIT)).toHaveTextContent(
      'Email/số điện thoại hoặc mật khẩu không đúng',
    );
    expect(router.push).not.toHaveBeenCalled();
  });

  it('2004 → gửi lại OTP rồi sang verify-otp với email', async () => {
    api.login.mockRejectedValueOnce(apiError(2004, 'Tài khoản chưa xác thực'));
    api.resendOtp.mockResolvedValueOnce({
      maskedEmail: 'a***@example.com',
      otpExpiresInSeconds: 300,
      resendAvailableInSeconds: 60,
    });
    await renderWithQuery(<LoginScreen />);
    await fill('an@example.com', 'Chay2026');
    await waitFor(() => expect(isDisabled()).toBe(false), WAIT);
    await fireEvent.press(screen.getByTestId('login-submit'));
    await waitFor(() => expect(router.push).toHaveBeenCalled(), WAIT);
    expect(api.resendOtp).toHaveBeenCalledWith({ identifier: 'an@example.com', purpose: 'REGISTER' });
    expect(router.push).toHaveBeenCalledWith({
      pathname: '/(auth)/verify-otp',
      params: expect.objectContaining({ purpose: 'REGISTER', identifier: 'an@example.com', resendIn: '60' }),
    });
  });
});
