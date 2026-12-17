/**
 * Số điện thoại Việt Nam, cùng luật với backend (common-lib ContactUtils + @VietnamPhone):
 * bỏ khoảng trắng, dấu chấm, gạch; 0xxx / 84xxx / +84xxx → +84xxx; hợp lệ khi ^\+84(3|5|7|8|9)[0-9]{8}$.
 */
const VALID_PHONE = /^\+84(3|5|7|8|9)[0-9]{8}$/;

export function normalizePhone(raw: string): string {
  const phone = raw.replace(/[\s.-]/g, '');
  if (phone.startsWith('+84')) {
    return phone;
  }
  if (phone.startsWith('84')) {
    return `+${phone}`;
  }
  if (phone.startsWith('0')) {
    return `+84${phone.slice(1)}`;
  }
  return phone;
}

/** Ô nhập số điện thoại chỉ nhận chữ số (0xxx hoặc 84xxx vẫn hợp lệ theo normalizePhone). */
export const digitsOnly = (raw: string): string => raw.replace(/\D/g, '');

/** Độ dài tối đa ô nhập: 84 + 9 số. */
export const PHONE_INPUT_MAX_LENGTH = 11;

export const isVietnamPhone = (raw: string): boolean => VALID_PHONE.test(normalizePhone(raw));

/** Hai số có cùng là một số sau khi chuẩn hóa (dùng kiểm tra trùng số trong danh sách liên hệ). */
export const samePhone = (a: string | null | undefined, b: string | null | undefined): boolean =>
  !!a && !!b && normalizePhone(a.trim()) === normalizePhone(b.trim());

/** "+84912345678" / "0912345678" → "0912 345 678" để hiển thị. Số không hợp lệ trả nguyên. */
export function formatPhone(raw: string | null | undefined): string {
  if (!raw) {
    return '';
  }
  const normalized = normalizePhone(raw.trim());
  if (!VALID_PHONE.test(normalized)) {
    return raw;
  }
  const local = `0${normalized.slice(3)}`;
  return `${local.slice(0, 4)} ${local.slice(4, 7)} ${local.slice(7)}`;
}
