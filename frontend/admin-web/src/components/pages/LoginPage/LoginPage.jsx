import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../../../context/AuthContext';
import { Icon } from '../../common/Icon';
import { LoginForm } from './components/LoginForm';

export default function LoginPage() {
  const { account, isAdmin, login, notice } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const from = location.state?.from || '/';
  if (account && isAdmin) return <Navigate to={from} replace />;

  return (
    <main className="login">
      <div className="login-card">
        <div className="brand">
          <span className="brand-mark"><Icon name="chart" /></span>
          VataS Admin
        </div>
        <h1>Bảng điều khiển quản trị</h1>
        <p>Thống kê và theo dõi toàn bộ hệ thống. Chỉ tài khoản có quyền ADMIN mới đăng nhập được.</p>
        <LoginForm
          notice={notice}
          onSubmit={async (identifier, password) => {
            await login(identifier, password);
            navigate(from, { replace: true });
          }}
        />
      </div>
    </main>
  );
}
