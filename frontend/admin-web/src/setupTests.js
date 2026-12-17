import * as matchers from '@testing-library/jest-dom/matchers';
import { cleanup } from '@testing-library/react';

// Dùng API toàn cục của Vitest (globals: true) thay vì import 'vitest': trên Windows, chữ ổ đĩa F: / f: khác nhau
// có thể nạp hai bản vitest và làm hỏng việc đăng ký test.
expect.extend(matchers);

// jsdom không có ResizeObserver / matchMedia: giả lập bề rộng 600px để biểu đồ được vẽ trong test
class ResizeObserverMock {
  constructor(cb) {
    this.cb = cb;
  }
  observe(el) {
    this.cb([{ target: el, contentRect: { width: 600, height: 300 } }]);
  }
  disconnect() {}
  unobserve() {}
}
globalThis.ResizeObserver = ResizeObserverMock;
window.matchMedia ??= (query) => ({ matches: false, media: query, addEventListener() {}, removeEventListener() {} });
window.scrollTo = vi.fn();

afterEach(() => {
  cleanup();
  sessionStorage.clear();
  vi.restoreAllMocks();
});
