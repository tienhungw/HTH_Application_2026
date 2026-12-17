import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';

export default function AccessDenied() {
  const { logout } = useAuth();
  return (
    <main className="error-page">
      <div>
        <div className="code">403</div>
        <h1>Không có quyền truy cập</h1>
        <p>Trang này chỉ dành cho tài khoản quản trị (ADMIN).</p>
        <button className="btn primary" type="button" onClick={logout}>Đăng nhập tài khoản khác</button>{' '}
        <Link className="btn" to="/">Về tổng quan</Link>
      </div>
    </main>
  );
}
