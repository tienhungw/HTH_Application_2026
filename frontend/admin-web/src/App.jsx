import { Route, Routes } from 'react-router-dom';
import './App.css';
import './components/css/components.css';
import './components/css/charts.css';
import { RequireAdmin } from './components/authentication/RequireAdmin';
import AccessDenied from './components/error/AccessDenied';
import NotFound from './components/error/NotFound';
import { AdminLayout } from './components/layout/AdminLayout';
import LoginPage from './components/pages/LoginPage/LoginPage';
import OverviewPage from './components/pages/OverviewPage/OverviewPage';
import UsersPage from './components/pages/UsersPage/UsersPage';
import RunsPage from './components/pages/RunsPage/RunsPage';
import ClubsPage from './components/pages/ClubsPage/ClubsPage';
import DevicesPage from './components/pages/DevicesPage/DevicesPage';
import ReportsPage from './components/pages/ReportsPage/ReportsPage';
import RoutesPage from './components/pages/RoutesPage/RoutesPage';
import ArticlesPage from './components/pages/ArticlesPage/ArticlesPage';

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/403" element={<AccessDenied />} />
      <Route
        element={
          <RequireAdmin>
            <AdminLayout />
          </RequireAdmin>
        }
      >
        <Route index element={<OverviewPage />} />
        <Route path="users" element={<UsersPage />} />
        <Route path="runs" element={<RunsPage />} />
        <Route path="clubs" element={<ClubsPage />} />
        <Route path="devices" element={<DevicesPage />} />
        <Route path="reports" element={<ReportsPage />} />
        <Route path="articles" element={<ArticlesPage />} />
        <Route path="routes" element={<RoutesPage />} />
      </Route>
      <Route path="*" element={<NotFound />} />
    </Routes>
  );
}
