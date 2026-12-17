import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import './index.css';
import App from './App';
import { AuthProvider } from './context/AuthContext';
import reportWebVitals from './reportWebVitals';

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <BrowserRouter basename="/admin">
      <AuthProvider>
        <App />
      </AuthProvider>
    </BrowserRouter>
  </StrictMode>,
);

// Đo hiệu năng tải trang (LCP, CLS, FCP, TTFB); chỉ in ra console khi chạy dev
if (import.meta.env.DEV) reportWebVitals((m) => console.info(`[web-vitals] ${m.name}: ${Math.round(m.value * 1000) / 1000}`));
