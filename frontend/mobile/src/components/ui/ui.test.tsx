import { StyleSheet } from 'react-native';
import { fireEvent, render, screen } from '@testing-library/react-native';
import '@/lib/i18n';
import { colors, fonts } from '@/constants/theme';
import { Button } from './Button';
import { Input } from './Input';
import { TabBar } from './TabBar';
import { Text } from './Text';

const flat = (style: unknown) => StyleSheet.flatten(style as never) ?? {};

describe('Button', () => {
  it('bấm được khi bình thường', async () => {
    const onPress = jest.fn();
    await render(<Button title="Nút chính" onPress={onPress} testID="btn" />);
    await fireEvent.press(screen.getByTestId('btn'));
    expect(onPress).toHaveBeenCalledTimes(1);
  });

  it('disabled: không bấm được, nền disabledBg', async () => {
    const onPress = jest.fn();
    await render(<Button title="Xác nhận" disabled onPress={onPress} testID="btn" />);
    const button = screen.getByTestId('btn');
    expect(button.props.accessibilityState).toMatchObject({ disabled: true });
    expect(button.props.onPress).toBeUndefined();
    expect(flat(button.props.style).backgroundColor).toBe(colors.disabledBg);
  });

  it('variant disabled cũng không bấm được', async () => {
    const onPress = jest.fn();
    await render(<Button title="Xác nhận" variant="disabled" onPress={onPress} testID="btn" />);
    expect(screen.getByTestId('btn').props.onPress).toBeUndefined();
  });

  it('loading: hiện vòng quay, không bấm được', async () => {
    const onPress = jest.fn();
    await render(<Button title="Đang gửi" loading onPress={onPress} testID="btn" />);
    expect(screen.getByTestId('btn-loading')).toBeTruthy();
    expect(screen.getByTestId('btn').props.accessibilityState).toMatchObject({ busy: true, disabled: true });
    expect(screen.getByTestId('btn').props.onPress).toBeUndefined();
  });
});

describe('Input', () => {
  it('hiện nhãn và lỗi dưới ô', async () => {
    await render(<Input label="Số điện thoại" error="Số điện thoại không hợp lệ" />);
    expect(screen.getByText('Số điện thoại')).toBeTruthy();
    const error = screen.getByText('Số điện thoại không hợp lệ');
    expect(flat(error.props.style).color).toBe(colors.dangerText);
  });

  it('ô mật khẩu: nút hiện / ẩn', async () => {
    await render(<Input label="Mật khẩu" password defaultValue="abc" />);
    expect(screen.getByLabelText('Mật khẩu').props.secureTextEntry).toBe(true);
    await fireEvent.press(screen.getByLabelText('Hiện mật khẩu'));
    expect(screen.getByLabelText('Mật khẩu').props.secureTextEntry).toBe(false);
    expect(screen.getByLabelText('Ẩn mật khẩu')).toBeTruthy();
  });

  it('đơn vị bên phải', async () => {
    await render(<Input label="Cân nặng" unit="kg" />);
    expect(screen.getByText('kg')).toBeTruthy();
  });
});

describe('TabBar', () => {
  it('đánh dấu tab đang chọn: màu lam, chữ 600; tab khác muted', async () => {
    await render(<TabBar active="friends" onTabPress={jest.fn()} onRunPress={jest.fn()} />);

    expect(screen.getByTestId('tab-friends').props.accessibilityState).toMatchObject({ selected: true });
    expect(screen.getByTestId('tab-index').props.accessibilityState).toMatchObject({ selected: false });
    const selectedLabel = flat(screen.getByText('Bạn bè').props.style);
    expect(selectedLabel).toMatchObject({ color: colors.primary, fontFamily: fonts.semibold });
    const otherLabel = flat(screen.getByText('Trang chủ').props.style);
    expect(otherLabel).toMatchObject({ color: colors.muted, fontFamily: fonts.regular });
  });

  it('bấm tab và nút Chạy ở giữa (ô vuông nền ink)', async () => {
    const onTabPress = jest.fn();
    const onRunPress = jest.fn();
    await render(<TabBar active="index" onTabPress={onTabPress} onRunPress={onRunPress} />);
    await fireEvent.press(screen.getByTestId('tab-clubs'));
    expect(onTabPress).toHaveBeenCalledWith('clubs');
    const run = screen.getByTestId('tab-run');
    expect(
      flat(typeof run.props.style === 'function' ? run.props.style({ pressed: false }) : run.props.style),
    ).toMatchObject({
      backgroundColor: colors.ink,
    });
    await fireEvent.press(run);
    expect(onRunPress).toHaveBeenCalledTimes(1);
  });
});

describe('Text', () => {
  it('đổi fontSize lớn hơn variant → lineHeight tăng theo, không cắt emoji / dấu tiếng Việt', async () => {
    await render(
      <>
        <Text testID="big" style={{ fontSize: 32 }}>
          🏆
        </Text>
        <Text testID="own" style={{ fontSize: 32, lineHeight: 34 }}>
          Ế
        </Text>
        <Text testID="normal">a</Text>
      </>,
    );
    expect(flat(screen.getByTestId('big').props.style).lineHeight).toBeGreaterThanOrEqual(40);
    expect(flat(screen.getByTestId('own').props.style).lineHeight).toBe(34);
    expect(flat(screen.getByTestId('normal').props.style).lineHeight).toBe(24);
  });
});
