import '@/lib/i18n';
import { EMPTY_HEALTH, newContact, type ContactDraft, type HealthDraft } from '@/features/profile';
import { phoneSchema, validateContacts, validateHealth, validatePersonal } from './schemas';

const TODAY = '2026-11-23';

describe('B1 ngày sinh (@ValidDateOfBirth 10–100 tuổi)', () => {
  it('dưới 10 tuổi → lỗi', () => {
    expect(validatePersonal({ dateOfBirth: '2016-11-24', bio: '' }, TODAY).dateOfBirth).toBeDefined();
  });

  it('đúng 10 tuổi → hợp lệ', () => {
    expect(validatePersonal({ dateOfBirth: '2016-11-23', bio: '' }, TODAY)).toEqual({});
  });

  it('trên 100 tuổi → lỗi', () => {
    expect(validatePersonal({ dateOfBirth: '1925-11-22', bio: '' }, TODAY).dateOfBirth).toBeDefined();
  });

  it('ngày tương lai → lỗi', () => {
    expect(validatePersonal({ dateOfBirth: '2026-11-24', bio: '' }, TODAY).dateOfBirth).toMatch(/tương lai/);
  });

  it('chưa chọn → lỗi', () => {
    expect(validatePersonal({ dateOfBirth: null, bio: '' }, TODAY).dateOfBirth).toBeDefined();
  });

  it('hợp lệ', () => {
    expect(validatePersonal({ dateOfBirth: '2003-08-15', bio: 'Chạy quanh Hồ Tây' }, TODAY)).toEqual({});
  });

  it('tiểu sử quá 500 ký tự → lỗi', () => {
    expect(validatePersonal({ dateOfBirth: '2003-08-15', bio: 'a'.repeat(501) }, TODAY).bio).toBeDefined();
  });
});

describe('B0 số điện thoại (@VietnamPhone)', () => {
  it.each(['0912345678', '+84912345678'])('hợp lệ: %s', (v) => expect(phoneSchema.safeParse(v).success).toBe(true));
  it.each(['', '0212345678', '12345'])('không hợp lệ: "%s"', (v) =>
    expect(phoneSchema.safeParse(v).success).toBe(false),
  );
});

const health = (patch: Partial<HealthDraft>): HealthDraft => ({
  ...EMPTY_HEALTH,
  gender: 'MALE',
  heightCm: '172',
  weightKg: '64',
  conditions: { none: true, codes: [], other: false, note: '' },
  ...patch,
});

describe('B2 chiều cao / cân nặng', () => {
  it.each(['80', '250', '170.5', '170,5', '80.0'])('chiều cao hợp lệ: %s', (v) => {
    expect(validateHealth(health({ heightCm: v })).heightCm).toBeUndefined();
  });

  it.each(['79.9', '250.1'])('chiều cao ngoài 80–250: %s', (v) => {
    expect(validateHealth(health({ heightCm: v })).heightCm).toMatch(/80 đến 250/);
  });

  it.each(['20', '300', '64,5'])('cân nặng hợp lệ: %s', (v) => {
    expect(validateHealth(health({ weightKg: v })).weightKg).toBeUndefined();
  });

  it.each(['19.9', '300.1'])('cân nặng ngoài 20–300: %s', (v) => {
    expect(validateHealth(health({ weightKg: v })).weightKg).toMatch(/20 đến 300/);
  });

  it('2 chữ số thập phân → lỗi (cả dấu chấm và dấu phẩy)', () => {
    expect(validateHealth(health({ heightCm: '170.55' })).heightCm).toMatch(/1 chữ số thập phân/);
    expect(validateHealth(health({ weightKg: '64,25' })).weightKg).toMatch(/1 chữ số thập phân/);
  });

  it('chưa chọn giới tính, chưa chọn tiền sử bệnh → lỗi', () => {
    const errors = validateHealth(
      health({ gender: null, conditions: { none: false, codes: [], other: false, note: '' } }),
    );
    expect(errors.gender).toBeDefined();
    expect(errors.conditions).toBeDefined();
  });
});

describe('B2 ngưỡng nhịp tim (U13)', () => {
  it('trống → hợp lệ', () => expect(validateHealth(health({ hrThreshold: '' })).hrThreshold).toBeUndefined());
  it('99 → lỗi', () => expect(validateHealth(health({ hrThreshold: '99' })).hrThreshold).toBeDefined());
  it('221 → lỗi', () => expect(validateHealth(health({ hrThreshold: '221' })).hrThreshold).toBeDefined());
  it('150 → hợp lệ', () => expect(validateHealth(health({ hrThreshold: '150' })).hrThreshold).toBeUndefined());
});

const contact = (phoneNumber: string, isDefault = false, contactName = 'Nguyễn Văn Bình'): ContactDraft => ({
  ...newContact(isDefault),
  contactName,
  phoneNumber,
});

describe('B3 người liên hệ', () => {
  const OWN = '+84900000000';

  it('0 người → lỗi', () => {
    expect(validateContacts([], OWN).list).toMatch(/ít nhất 1/);
  });

  it('6 người → lỗi', () => {
    const six = Array.from({ length: 6 }, (_, i) => contact(`091234567${i}`, i === 0));
    expect(validateContacts(six, OWN).list).toMatch(/Tối đa 5/);
  });

  it('trùng số nhau → lỗi ở dòng sau', () => {
    const v = validateContacts([contact('0912345678', true), contact('+84 912 345 678')], OWN);
    expect(v.conflicts[1]?.phoneNumber).toMatch(/trùng/);
    expect(v.conflicts[0]).toBeUndefined();
  });

  it('trùng số của chính mình → lỗi', () => {
    const v = validateContacts([contact('0900000000', true)], OWN);
    expect(v.conflicts[0]?.phoneNumber).toMatch(/chính bạn/);
  });

  it('phải đúng một người mặc định', () => {
    expect(validateContacts([contact('0912345678'), contact('0987654321')], OWN).list).toMatch(/mặc định/);
    expect(validateContacts([contact('0912345678', true), contact('0987654321', true)], OWN).list).toMatch(/mặc định/);
    expect(validateContacts([contact('0912345678', true), contact('0987654321')], OWN)).toEqual({
      rows: {},
      conflicts: {},
      list: null,
    });
  });

  it('tên dưới 2 ký tự, SĐT sai → lỗi đúng ô', () => {
    const v = validateContacts([contact('123', true, 'A')], OWN);
    expect(v.rows[0]?.contactName).toBeDefined();
    expect(v.rows[0]?.phoneNumber).toBeDefined();
  });

  it('chọn "Khác" thì phải nhập mối quan hệ, tối đa 30 ký tự', () => {
    const base = contact('0912345678', true);
    expect(validateContacts([{ ...base, relationship: 'other' }], OWN).rows[0]?.relationship).toBeDefined();
    expect(
      validateContacts([{ ...base, relationship: 'other', relationshipOther: 'x'.repeat(31) }], OWN).rows[0]
        ?.relationship,
    ).toBeDefined();
    expect(validateContacts([{ ...base, relationship: 'other', relationshipOther: 'Chú' }], OWN).rows).toEqual({});
  });
});
