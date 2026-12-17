import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';

/** Chặn route khi chưa đăng nhập (→ /login, nhớ trang định vào) hoặc không phải ADMIN (→ /403). */
export function RequireAdmin({ children }) {
  const { account, isAdmin } = useAuth();
  const location = useLocation();
  if (!account) return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  if (!isAdmin) return <Navigate to="/403" replace />;
  return children;
}
