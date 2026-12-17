import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Trang admin phục vụ dưới /admin/ (nginx). Khi dev, /api được chuyển tới nginx của docker compose (cổng 80)
// nên trình duyệt chỉ thấy một origin, không cần CORS.
export default defineConfig({
  base: '/admin/',
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': { target: process.env.VITE_API_PROXY || 'http://localhost', changeOrigin: true },
    },
  },
  build: { outDir: 'dist', sourcemap: false },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: './src/setupTests.js',
    css: false,
  },
});
