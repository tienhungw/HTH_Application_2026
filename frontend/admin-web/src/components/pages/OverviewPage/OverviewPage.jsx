import { useNavigate } from 'react-router-dom';
import { useApi } from '../../../hooks/useApi';
import { authService } from '../../../service/authService';
import { clubService } from '../../../service/clubService';
import { deviceService } from '../../../service/deviceService';
import { reportService } from '../../../service/reportService';
import { routeService } from '../../../service/routeService';
import { runService } from '../../../service/runService';
import { userService } from '../../../service/userService';
import { dayLabel, dec, km, monthLabel, num, sum, vnDate } from '../../../utils/format';
import { AreaChart } from '../../charts/AreaChart';
import { ColumnChart } from '../../charts/ColumnChart';
import { HBarChart } from '../../charts/HBarChart';
import { seriesColor } from '../../charts/tooltip';
import { Card } from '../../common/Card';
import { ErrorBanner } from '../../common/Feedback';
import { StatTile } from '../../common/StatTile';
import { HeroSummary } from './components/HeroSummary';
import { ServiceHealth } from './components/ServiceHealth';
import { TodoList } from './components/TodoList';

/** Tổng quan: số liệu chính của mọi service, việc cần xử lý, sức khỏe service, xu hướng 30 ngày. */
export default function OverviewPage() {
  const navigate = useNavigate();
  const me = useApi(authService.me);
  const users = useApi(userService.statistics);
  const runs = useApi(runService.statistics);
  const clubs = useApi(clubService.statistics);
  const devices = useApi(deviceService.statistics);
  const reports = useApi(reportService.statistics);
  const routes = useApi(() => routeService.statistics(30));
  const ranker = useApi(routeService.ranker);
  const flagged = useApi(() => runService.flagged({ status: 'SUSPECTED', size: 1 }));

  const U = users.data;
  const R = runs.data;
  const C = clubs.data;
  const D = devices.data;
  const F = reports.data;
  const T = routes.data;
  const days = R?.runsLast30Days ?? [];
  const runs30 = sum(days, (d) => d.runCount);
  const dist30 = sum(days, (d) => d.distanceMeters);

  const health = (q) => (q.error ? 'error' : q.data !== undefined ? 'ok' : 'loading');
  const all = [me, users, runs, clubs, devices, reports, routes];
  const services = [
    ['API Gateway', all.some((q) => q.data !== undefined) ? 'ok' : all.every((q) => q.error) ? 'error' : 'loading'],
    ['Auth service', health(me)],
    ['User service', health(users)],
    ['Running service', health(runs)],
    ['Club service', health(clubs)],
    ['Device service', health(devices)],
    ['Social service', health(reports)],
    ['Route service (AI)', health(routes)],
  ];

  const todo = [
    { n: flagged.data?.totalElements, title: 'Buổi chạy nghi gian lận', sub: 'Chờ admin xem xét', to: '/runs', tone: 'warning' },
    { n: F?.byStatus?.PENDING, title: 'Phản hồi / báo cáo chờ xử lý', sub: `${num(F?.byStatus?.IN_PROGRESS ?? 0)} đang xử lý`, to: '/reports?status=PENDING', tone: 'warning' },
    { n: C?.requestsByStatus?.PENDING, title: 'Yêu cầu tạo CLB chờ duyệt', sub: 'Người dùng xin mở câu lạc bộ mới', to: '/clubs', tone: 'warning' },
    { n: C?.eventsByStatus?.PENDING_APPROVAL, title: 'Sự kiện chờ duyệt', sub: 'Sự kiện CLB chưa được công bố', to: '/clubs', tone: 'warning' },
    { n: U?.lockedUsers, title: 'Tài khoản đang bị khóa', sub: `${num(U?.pendingUsers ?? 0)} tài khoản chờ xác minh`, to: '/users?status=LOCKED', tone: 'serious' },
    { n: D?.disabledDevices, title: 'Thiết bị bị vô hiệu hóa', sub: `${num(D?.multiPairedDevices ?? 0)} thiết bị dùng chung nhiều tài khoản`, to: '/devices', tone: 'serious' },
  ];

  const dayRows = days.map((d) => [vnDate(d.label), num(d.runCount), dec(d.distanceMeters / 1000, 1)]);
  const failed = [['người dùng', users], ['buổi chạy', runs], ['CLB', clubs], ['thiết bị', devices], ['phản hồi', reports], ['gợi ý tuyến', routes]]
    .filter(([, q]) => q.error);

  return (
    <div className="grid">
      {failed.map(([what, q]) => <ErrorBanner key={what} error={q.error} what={`Không lấy được thống kê ${what}`} />)}
      <HeroSummary runs={R} users={U} clubs={C} devices={D} />
      <div className="tiles">
        <StatTile label="Người dùng" value={num(U?.totalUsers)} onClick={() => navigate('/users')}
          foot={<><b>+{num(U?.newUsersByMonth?.at(-1)?.count ?? 0)}</b> trong tháng này</>} />
        <StatTile label="Buổi chạy 30 ngày" value={num(runs30)} onClick={() => navigate('/runs')} foot={<><b>{km(dist30, 0)}</b> quãng đường</>} />
        <StatTile label="SOS 30 ngày" value={num(R?.sosLast30Days)} onClick={() => navigate('/runs')}
          foot={<><b>{num(R?.sosSourcesLast30Days?.AUTO_HEART_RATE ?? 0)}</b> tự động theo nhịp tim</>} />
        <StatTile label="Cảnh báo nhịp tim" value={num(R?.heartRateAlertsLast30Days)} onClick={() => navigate('/runs')}
          foot={<><b>{num(R?.alertOutcomesLast30Days?.MISSED ?? 0)}</b> không được phản hồi</>} />
        <StatTile label="Gợi ý tuyến 30 ngày" value={num(T?.suggestions)} onClick={() => navigate('/routes')}
          foot={<><b>{T?.selectionRate === null || T?.selectionRate === undefined ? '—' : `${dec(T.selectionRate * 100, 0)}%`}</b> lần có tuyến được chọn</>} />
        <StatTile label="Thành viên CLB" value={num(C?.totalMemberships)} onClick={() => navigate('/clubs')}
          foot={<><b>{num(C?.eventsByStatus?.PUBLISHED ?? 0)}</b> sự kiện đang công bố</>} />
      </div>
      <div className="grid g21">
        <Card title="Quãng đường mỗi ngày" sub="30 ngày gần nhất, toàn hệ thống (km)" table={{ columns: ['Ngày', 'Buổi chạy', 'Quãng đường (km)'], rows: dayRows }}>
          <AreaChart data={days.map((d) => ({ label: dayLabel(d.label), title: vnDate(d.label), value: d.distanceMeters / 1000 }))} format={(v) => dec(v, 1)} unit=" km" height={340} />
        </Card>
        <Card title="Cần xử lý" sub="Bấm để mở danh sách">
          <TodoList items={todo} onOpen={navigate} />
        </Card>
      </div>
      <div className="grid g2">
        <Card title="Số buổi chạy mỗi ngày" sub="30 ngày gần nhất">
          <ColumnChart data={days.map((d) => ({ label: dayLabel(d.label), title: vnDate(d.label), value: d.runCount }))} unit=" buổi" />
        </Card>
        <Card title="Người dùng mới theo tháng" sub="12 tháng gần nhất"
          table={{ columns: ['Tháng', 'Người dùng mới'], rows: (U?.newUsersByMonth ?? []).map((m) => [vnDate(m.month), num(m.count)]) }}>
          <ColumnChart data={(U?.newUsersByMonth ?? []).map((m) => ({ label: monthLabel(m.month), title: `Tháng ${vnDate(m.month)}`, value: m.count }))}
            color={seriesColor(2)} unit=" người" />
        </Card>
      </div>
      <div className="grid g2">
        <Card title="Tình trạng các service" sub="Kiểm tra mỗi lần tải số liệu">
          <ServiceHealth services={services} rankerVersion={ranker.data?.loadedVersion} />
        </Card>
        <Card title="CLB đông thành viên nhất" sub="Top theo số thành viên">
          <HBarChart entries={(C?.topClubsByMembers ?? []).map((c) => ({ label: c.name, value: c.memberCount }))} color={seriesColor(6)} />
        </Card>
      </div>
    </div>
  );
}
