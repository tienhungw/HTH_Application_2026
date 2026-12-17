import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { authService } from '../service/authService';

const AuthContext = createContext(null);

/** Tài khoản admin đang đăng nhập; hết phiên (refresh token hỏng) → về trang đăng nhập kèm thông báo. */
export function AuthProvider({ children }) {
  const [account, setAccount] = useState(() => authService.current());
  const [notice, setNotice] = useState('');

  useEffect(() => {
    const onExpired = () => {
      setAccount(null);
      setNotice('Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.');
    };
    window.addEventListener('auth:expired', onExpired);
    return () => window.removeEventListener('auth:expired', onExpired);
  }, []);

  const login = useCallback(async (identifier, password) => {
    const acc = await authService.login(identifier, password);
    setNotice('');
    setAccount(acc);
    return acc;
  }, []);

  const logout = useCallback(async () => {
    await authService.logout();
    setNotice('Đã đăng xuất.');
    setAccount(null);
  }, []);

  const value = useMemo(() => ({ account, isAdmin: account?.role === 'ADMIN', login, logout, notice }), [account, login, logout, notice]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth phải dùng bên trong AuthProvider');
  return ctx;
}
