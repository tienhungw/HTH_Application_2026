import {
  GoalRangeError,
  buildSuggestionRequest,
  clampGoal,
  formatGoalValue,
  isInCoverage,
  needsHealthConfirm,
  parseGoalInput,
  stepGoal,
} from './goal';

const START = { lat: 20.9365631, lng: 105.7014037 };

describe('buildSuggestionRequest', () => {
  it('5 km → goalValue 5000 mét, routeType LOOP', () => {
    expect(buildSuggestionRequest({ type: 'DISTANCE', value: 5 }, START)).toEqual({
      latitude: 20.9365631,
      longitude: 105.7014037,
      routeType: 'LOOP',
      goalType: 'DISTANCE',
      goalValue: 5000,
    });
  });

  it('5,5 km → 5500; calo giữ nguyên số', () => {
    expect(buildSuggestionRequest({ type: 'DISTANCE', value: 5.5 }, START).goalValue).toBe(5500);
    const cal = buildSuggestionRequest({ type: 'CALORIES', value: 350 }, START);
    expect(cal).toMatchObject({ goalType: 'CALORIES', goalValue: 350, routeType: 'LOOP' });
  });

  it('0,5 km → lỗi; 30,5 km → lỗi; 40 kcal → lỗi', () => {
    expect(() => buildSuggestionRequest({ type: 'DISTANCE', value: 0.5 }, START)).toThrow(GoalRangeError);
    expect(() => buildSuggestionRequest({ type: 'DISTANCE', value: 30.5 }, START)).toThrow(GoalRangeError);
    expect(() => buildSuggestionRequest({ type: 'CALORIES', value: 40 }, START)).toThrow(GoalRangeError);
  });

  it('biên 1 km và 30 km hợp lệ (1000 / 30000 mét)', () => {
    expect(buildSuggestionRequest({ type: 'DISTANCE', value: 1 }, START).goalValue).toBe(1000);
    expect(buildSuggestionRequest({ type: 'DISTANCE', value: 30 }, START).goalValue).toBe(30000);
  });
});

describe('bộ chọn mục tiêu', () => {
  it('bước 0,5 km', () => {
    expect(stepGoal('DISTANCE', 5, 1)).toBe(5.5);
    expect(stepGoal('DISTANCE', 5, -1)).toBe(4.5);
  });

  it('bước 50 kcal', () => {
    expect(stepGoal('CALORIES', 300, 1)).toBe(350);
    expect(stepGoal('CALORIES', 300, -1)).toBe(250);
  });

  it('không vượt biên', () => {
    expect(stepGoal('DISTANCE', 30, 1)).toBe(30);
    expect(stepGoal('DISTANCE', 1, -1)).toBe(1);
    expect(stepGoal('CALORIES', 3000, 1)).toBe(3000);
    expect(stepGoal('CALORIES', 50, -1)).toBe(50);
  });

  it('cộng dồn nhiều lần không lệch số thực', () => {
    let v = 1;
    for (let i = 0; i < 9; i += 1) {
      v = stepGoal('DISTANCE', v, 1);
    }
    expect(v).toBe(5.5);
  });

  it('nhập tay ngoài khoảng bị kẹp và báo', () => {
    expect(parseGoalInput('DISTANCE', '45')).toEqual({ value: 30, clamped: true });
    expect(parseGoalInput('DISTANCE', '0,2')).toEqual({ value: 1, clamped: true });
    expect(parseGoalInput('CALORIES', '5000')).toEqual({ value: 3000, clamped: true });
    expect(parseGoalInput('CALORIES', '10')).toEqual({ value: 50, clamped: true });
  });

  it('nhập tay trong khoảng: làm tròn theo bước, nhận dấu phẩy', () => {
    expect(parseGoalInput('DISTANCE', '7,5')).toEqual({ value: 7.5, clamped: false });
    expect(parseGoalInput('DISTANCE', '5,3')).toEqual({ value: 5.5, clamped: false });
    expect(parseGoalInput('CALORIES', '320')).toEqual({ value: 300, clamped: false });
    expect(parseGoalInput('DISTANCE', 'abc')).toBeNull();
    expect(clampGoal('DISTANCE', 12)).toEqual({ value: 12, clamped: false });
  });

  it('hiển thị "5,0" km và "300" kcal', () => {
    expect(formatGoalValue('DISTANCE', 5)).toBe('5,0');
    expect(formatGoalValue('CALORIES', 300)).toBe('300');
  });
});

describe('điều kiện mở E2', () => {
  const full = { dateOfBirth: '2000-05-20', health: { weightKg: 64 } };

  it('thiếu cân nặng + mục tiêu calo → mở', () => {
    expect(needsHealthConfirm({ dateOfBirth: '2000-05-20', health: null }, 'CALORIES')).toEqual({
      needDob: false,
      needWeight: true,
      open: true,
    });
  });

  it('đủ thông tin → không mở', () => {
    expect(needsHealthConfirm(full, 'CALORIES').open).toBe(false);
    expect(needsHealthConfirm(full, 'DISTANCE').open).toBe(false);
  });

  it('thiếu ngày sinh → mở (cả mục tiêu quãng đường)', () => {
    expect(needsHealthConfirm({ health: { weightKg: 64 } }, 'DISTANCE')).toMatchObject({ needDob: true, open: true });
  });

  it('thiếu cân nặng nhưng mục tiêu quãng đường → không mở', () => {
    expect(needsHealthConfirm({ dateOfBirth: '2000-05-20', health: null }, 'DISTANCE').open).toBe(false);
  });

  it('server trả 8004 → luôn hỏi cân nặng', () => {
    expect(needsHealthConfirm(full, 'DISTANCE', true)).toMatchObject({ needWeight: true, open: true });
  });
});

describe('vùng có dữ liệu tuyến (route_db)', () => {
  it('điểm trong vùng / ngoài vùng', () => {
    expect(isInCoverage(START)).toBe(true);
    expect(isInCoverage({ lat: 21.03, lng: 105.85 })).toBe(false); // Hồ Hoàn Kiếm: ngoài đồ thị đang nạp
    expect(isInCoverage({ lat: 10.77, lng: 106.7 })).toBe(false);
  });
});
