import { useCallback, useEffect, useState } from 'react';

/**
 * Bề rộng thực của phần tử (ResizeObserver): biểu đồ vẽ theo pixel thật để chữ không bị méo.
 * Dùng callback ref: phần tử có thể xuất hiện muộn (sau khi dữ liệu về) mà vẫn được đo.
 */
export function useElementWidth() {
  const [node, setNode] = useState(null);
  const [width, setWidth] = useState(0);
  const ref = useCallback((el) => setNode(el), []);
  useEffect(() => {
    if (!node || typeof ResizeObserver === 'undefined') return undefined;
    const ro = new ResizeObserver((entries) => setWidth(Math.floor(entries[0].contentRect.width)));
    ro.observe(node);
    return () => ro.disconnect();
  }, [node]);
  return [ref, width];
}
