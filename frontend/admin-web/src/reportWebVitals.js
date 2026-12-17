/**
 * Đo chỉ số tải trang bằng PerformanceObserver của trình duyệt (không cần thư viện web-vitals):
 * FCP, LCP, CLS và TTFB. onReport nhận {name, value}.
 */
export default function reportWebVitals(onReport) {
  if (typeof onReport !== 'function' || typeof PerformanceObserver === 'undefined') return;
  const observe = (type, handle) => {
    try {
      new PerformanceObserver((list) => list.getEntries().forEach(handle)).observe({ type, buffered: true });
    } catch {
      /* trình duyệt không hỗ trợ loại này */
    }
  };
  observe('paint', (e) => e.name === 'first-contentful-paint' && onReport({ name: 'FCP', value: e.startTime }));
  observe('largest-contentful-paint', (e) => onReport({ name: 'LCP', value: e.startTime }));
  let cls = 0;
  observe('layout-shift', (e) => {
    if (!e.hadRecentInput) {
      cls += e.value;
      onReport({ name: 'CLS', value: cls });
    }
  });
  const nav = performance.getEntriesByType?.('navigation')?.[0];
  if (nav) onReport({ name: 'TTFB', value: nav.responseStart });
}
