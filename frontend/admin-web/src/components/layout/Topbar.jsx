import { useLocation } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { actions, useStore } from '../../store';
import { dateTime } from '../../utils/format';
import { titleOf } from '../config/navigation';
import { Icon } from '../common/Icon';

export function Topbar() {
  const { pathname } = useLocation();
  const { account, logout } = useAuth();
  const theme = useStore((s) => s.theme);
  const auto = useStore((s) => s.autoRefresh);
  const refreshedAt = useStore((s) => s.refreshedAt);
  return (
    <header className="topbar">
      <div>
        <h2>{titleOf(pathname)}</h2>
        <div className="sub">Cập nhật lúc {dateTime(refreshedAt)}</div>
      </div>
      <div className="spacer" />
      <label className="who" title="Tự tải lại mỗi 60 giây">
        <input type="checkbox" checked={auto} onChange={(e) => actions.setAutoRefresh(e.target.checked)} />
        Tự làm mới
      </label>
      <button className="btn" type="button" onClick={actions.refresh} title="Tải lại số liệu">
        <Icon name="refresh" size={16} />
        Làm mới
      </button>
      <button className="btn ghost" type="button" onClick={actions.toggleTheme} aria-label="Đổi giao diện sáng / tối" title="Giao diện sáng / tối">
        <Icon name={theme === 'dark' ? 'sun' : 'moon'} size={16} />
      </button>
      <span className="who">{account?.email}</span>
      <button className="btn ghost" type="button" onClick={logout}>
        <Icon name="logout" size={16} />
        Đăng xuất
      </button>
    </header>
  );
}
