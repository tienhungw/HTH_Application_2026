import { useCallback, useState } from 'react';
import { actions } from '../store';

/**
 * Chạy một thao tác ghi (khóa tài khoản, duyệt CLB…): giữ trạng thái đang gửi và lỗi để hiện trong form.
 * run(fn, successText) → trả kết quả của fn; lỗi thì giữ trong `error` và trả undefined (không ném ra).
 */
export function useAction() {
  const [pending, setPending] = useState(false);
  const [error, setError] = useState(null);

  const run = useCallback(async (fn, successText) => {
    setPending(true);
    setError(null);
    try {
      const result = await fn();
      if (successText) actions.toast(successText);
      return result ?? true;
    } catch (e) {
      setError(e);
      return undefined;
    } finally {
      setPending(false);
    }
  }, []);

  return { run, pending, error, clearError: () => setError(null) };
}
