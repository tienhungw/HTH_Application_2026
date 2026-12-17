/**
 * Tuổi tròn theo ngày (giống backend @ValidDateOfBirth: Period.between(dob, today).getYears(), giờ Việt Nam).
 * Ngày dạng "YYYY-MM-DD". Ngày sinh sai định dạng trả null.
 */
const ISO = /^(\d{4})-(\d{2})-(\d{2})$/;

export function ageOn(dateOfBirth: string, today: string): number | null {
  const b = ISO.exec(dateOfBirth);
  const n = ISO.exec(today);
  if (!b || !n) {
    return null;
  }
  const [by, bm, bd] = [Number(b[1]), Number(b[2]), Number(b[3])];
  const [ny, nm, nd] = [Number(n[1]), Number(n[2]), Number(n[3])];
  let age = ny - by;
  if (nm < bm || (nm === bm && nd < bd)) {
    age -= 1;
  }
  return age;
}

/** Ngày hôm nay theo giờ Việt Nam, dạng "YYYY-MM-DD" (không phụ thuộc múi giờ của máy). */
export function todayInVietnam(now: Date = new Date()): string {
  const vn = new Date(now.getTime() + 7 * 60 * 60 * 1000);
  return vn.toISOString().slice(0, 10);
}

/**
 * Ngưỡng cảnh báo nhịp tim hệ thống tự tính khi người dùng KHÔNG tự đặt — đúng công thức của running-service
 * (RunSessionServiceImpl.heartRateThreshold, application.yaml running.heart-rate): 90% × (220 − tuổi), có bệnh tim
 * (mã HEART) 80%; chưa có tuổi: 170; cắt về [100, 220]. Đổi hằng số ở server thì đổi cả ở đây.
 */
export const HR_ALERT = { ratio: 0.9, heartRatio: 0.8, defaultBpm: 170, min: 100, max: 220 } as const;
export const HEART_CONDITION_CODE = 'HEART';

export function estimatedAlertThreshold(age: number | null | undefined, hasHeartCondition = false): number {
  const raw =
    age === null || age === undefined
      ? HR_ALERT.defaultBpm
      : Math.round((hasHeartCondition ? HR_ALERT.heartRatio : HR_ALERT.ratio) * (220 - age));
  return Math.max(HR_ALERT.min, Math.min(HR_ALERT.max, raw));
}
