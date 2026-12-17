/**
 * UUID v4 (clientMessageId của tin nhắn) không dùng thư viện: crypto.getRandomValues nếu môi trường có, không thì
 * Math.random (đủ cho mục đích chống gửi trùng, không dùng cho bảo mật).
 */
export function uuidv4(random: (bytes: Uint8Array) => void = defaultRandom): string {
  const b = new Uint8Array(16);
  random(b);
  b[6] = ((b[6] ?? 0) & 0x0f) | 0x40; // phiên bản 4
  b[8] = ((b[8] ?? 0) & 0x3f) | 0x80; // biến thể RFC 4122
  const hex = Array.from(b, (x) => x.toString(16).padStart(2, '0')).join('');
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}

function defaultRandom(bytes: Uint8Array) {
  const c = (globalThis as { crypto?: { getRandomValues?: (a: Uint8Array) => Uint8Array } }).crypto;
  if (c?.getRandomValues) {
    c.getRandomValues(bytes);
    return;
  }
  for (let i = 0; i < bytes.length; i += 1) {
    bytes[i] = Math.floor(Math.random() * 256);
  }
}

export const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
