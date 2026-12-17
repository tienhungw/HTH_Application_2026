import { useEffect } from 'react';
import { Outlet, useLocation } from 'react-router-dom';
import { useAutoRefresh } from '../../hooks/useAutoRefresh';
import { titleOf } from '../config/navigation';
import { hideTip } from '../charts/tooltip';
import { Toaster } from '../common/Toaster';
import { Sidebar } from './Sidebar';
import { Topbar } from './Topbar';

export function AdminLayout() {
  const { pathname } = useLocation();
  useAutoRefresh();
  useEffect(() => {
    document.title = `${titleOf(pathname)} · VataS Admin`;
    hideTip();
    window.scrollTo(0, 0);
  }, [pathname]);
  useEffect(() => {
    window.addEventListener('scroll', hideTip, { passive: true });
    return () => window.removeEventListener('scroll', hideTip);
  }, []);
  return (
    <div className="shell">
      <Sidebar />
      <div className="main">
        <Topbar />
        <main className="content">
          <Outlet />
        </main>
      </div>
      <Toaster />
    </div>
  );
}
