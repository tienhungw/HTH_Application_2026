import { useState } from 'react';

/**
 * Trang hiện tại (0-based) cho danh sách có thanh chuyển trang.
 * - resetKey: chuỗi mô tả điều kiện lọc (phạm vi, từ khóa, bộ lọc…); đổi resetKey → tự về trang đầu.
 * - clamp(totalPages, settled): gọi trong lúc render sau khi có dữ liệu; nếu trang hiện tại vượt quá số trang
 *   (vd. vừa hủy kết bạn người duy nhất ở trang cuối) thì lùi về trang cuối còn lại. settled = false khi đang hiện
 *   dữ liệu tạm của trang trước, để không lùi nhầm.
 */
export function usePageState(resetKey: string) {
  const [state, setState] = useState({ key: resetKey, page: 0 });
  const page = state.key === resetKey ? state.page : 0;
  const setPage = (next: number) => setState({ key: resetKey, page: next });
  const clamp = (totalPages: number, settled: boolean) => {
    // Cập nhật state trong lúc render (React cho phép khi có điều kiện dừng): không cần effect
    if (settled && totalPages > 0 && page >= totalPages) setState({ key: resetKey, page: totalPages - 1 });
  };
  return { page, setPage, clamp };
}
