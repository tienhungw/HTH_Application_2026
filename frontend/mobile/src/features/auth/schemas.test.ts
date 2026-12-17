import '@/lib/i18n';
import { isStrongPassword, isVietnamPhone, loginSchema, normalizePhone, registerSchema, resetSchema } from './schemas';

const validRegister = {
  email: 'an@example.com',
  phoneNumber: '0912345678',
  displayName: 'Nguyễn An',
  password: 'Chay2026',
  confirmPassword: 'Chay2026',
};

describe('mật khẩu (@StrongPassword)', () => {
  it.each([
    ['thiếu chữ hoa', 'chay2026x'],
    ['thiếu chữ số', 'ChayBoSang'],
    ['có khoảng trắng', 'Chay 2026'],
    ['7 ký tự', 'Chay202'],
    ['65 ký tự', `Aa1${'x'.repeat(62)}`],
  ])('không hợp lệ: %s', (_, value) => {
    expect(isStrongPassword(value)).toBe(false);
    expect(registerSchema.safeParse({ ...validRegister, password: value, confirmPassword: value }).success).toBe(false);
  });

  it('hợp lệ: 8 và 64 ký tự', () => {
    expect(isStrongPassword('Chay2026')).toBe(true);
    expect(isStrongPassword(`Aa1${'x'.repeat(61)}`)).toBe(true);
  });
});

describe('số điện thoại VN', () => {
  it.each(['0912345678', '84 912 345 678', '+84.383.456.789'])('hợp lệ: %s', (v) => {
    expect(isVietnamPhone(v)).toBe(true);
  });

  it.each(['0212345678', '091234567', '+8491234567890'])('không hợp lệ: %s', (v) => {
    expect(isVietnamPhone(v)).toBe(false);
  });

  it('chuẩn hóa về +84', () => {
    expect(normalizePhone('0912-345-678')).toBe('+84912345678');
    expect(normalizePhone('84912345678')).toBe('+84912345678');
  });
});

describe('email', () => {
  it('đăng ký: email sai báo ở ô email', () => {
    const r = registerSchema.safeParse({ ...validRegister, email: 'an@' });
    expect(r.success).toBe(false);
    expect(r.error?.issues[0]?.path).toEqual(['email']);
  });

  it('đăng nhập nhận email hoặc SĐT', () => {
    expect(loginSchema.safeParse({ identifier: 'an@example.com', password: 'x' }).success).toBe(true);
    expect(loginSchema.safeParse({ identifier: '0912345678', password: 'x' }).success).toBe(true);
    expect(loginSchema.safeParse({ identifier: 'an', password: 'x' }).success).toBe(false);
  });
});

describe('xác nhận mật khẩu', () => {
  it('đăng ký: không khớp → lỗi ở confirmPassword', () => {
    const r = registerSchema.safeParse({ ...validRegister, confirmPassword: 'Chay2027' });
    expect(r.success).toBe(false);
    expect(r.error?.issues.map((i) => i.path.join('.'))).toEqual(['confirmPassword']);
  });

  it('đặt lại: không khớp → lỗi ở confirmNewPassword', () => {
    const r = resetSchema.safeParse({ newPassword: 'Chay2026', confirmNewPassword: 'Chay2025' });
    expect(r.error?.issues.map((i) => i.path.join('.'))).toEqual(['confirmNewPassword']);
  });

  it('form hợp lệ', () => {
    expect(registerSchema.safeParse(validRegister).success).toBe(true);
  });
});
