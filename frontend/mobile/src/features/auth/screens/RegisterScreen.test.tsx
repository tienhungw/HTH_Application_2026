import { fireEvent, screen, waitFor } from '@testing-library/react-native';
import '@/lib/i18n';
import { authApi } from '../api';
import { apiError, renderWithQuery, WAIT } from '../test-utils';
import { RegisterScreen } from './RegisterScreen';

jest.mock('expo-router', () => ({ router: { push: jest.fn(), replace: jest.fn(), back: jest.fn() } }));
jest.mock('../social', () => ({ getSocialToken: jest.fn(), signOutSocial: jest.fn() }));
jest.mock('../api', () => ({ authApi: { register: jest.fn() } }));

const api = jest.mocked(authApi);

async function fillValid() {
  const values: Record<string, string> = {
    'register-email': 'an@example.com',
    'register-phone': '0912345678',
    'register-name': 'Nguyễn An',
    'register-password': 'Chay2026',
    'register-confirm': 'Chay2026',
  };
  for (const [id, v] of Object.entries(values)) {
    await fireEvent.changeText(screen.getByTestId(id), v);
    await fireEvent(screen.getByTestId(id), 'blur');
  }
  await fireEvent.press(screen.getByTestId('register-terms'));
  await waitFor(
    () => expect(screen.getByTestId('register-submit').props.accessibilityState?.disabled).not.toBe(true),
    WAIT,
  );
}

beforeEach(() => jest.clearAllMocks());

describe('RegisterScreen (A3)', () => {
  it('2002 → lỗi gắn vào ô số điện thoại', async () => {
    api.register.mockRejectedValueOnce(apiError(2002, 'Số điện thoại đã được sử dụng'));
    await renderWithQuery(<RegisterScreen />);
    await fillValid();
    await fireEvent.press(screen.getByTestId('register-submit'));
    expect(await screen.findByTestId('register-phone-error', undefined, WAIT)).toHaveTextContent(
      'Số điện thoại đã được sử dụng',
    );
    expect(screen.queryByTestId('form-error')).toBeNull();
  });

  it('1001 → fieldErrors gắn vào đúng ô', async () => {
    api.register.mockRejectedValueOnce(
      apiError(1001, 'Dữ liệu không hợp lệ', {
        displayName: 'Tên hiển thị không hợp lệ',
        email: 'Email sai định dạng',
      }),
    );
    await renderWithQuery(<RegisterScreen />);
    await fillValid();
    await fireEvent.press(screen.getByTestId('register-submit'));
    expect(await screen.findByTestId('register-name-error', undefined, WAIT)).toHaveTextContent(
      'Tên hiển thị không hợp lệ',
    );
    expect(screen.getByTestId('register-email-error')).toHaveTextContent('Email sai định dạng');
  });
});
