import { NavLink } from 'react-router-dom';
import { NAV_ITEMS } from '../config/navigation';
import { Icon } from '../common/Icon';

export function Sidebar() {
  return (
    <aside className="side">
      <div className="brand">
        <span className="brand-mark"><Icon name="chart" /></span>
        <div>
          VataS
          <small>Quản trị hệ thống</small>
        </div>
      </div>
      <nav className="nav" aria-label="Điều hướng">
        {NAV_ITEMS.map((n) => (
          <NavLink key={n.path} to={n.path} end={n.path === '/'}>
            <Icon name={n.icon} />
            <span>{n.label}</span>
          </NavLink>
        ))}
      </nav>
      <div className="side-foot">Số liệu lấy trực tiếp từ các service. Giờ hiển thị theo giờ Việt Nam.</div>
    </aside>
  );
}
