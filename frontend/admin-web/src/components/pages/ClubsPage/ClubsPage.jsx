import { useState } from 'react';
import { useApi } from '../../../hooks/useApi';
import { usePagedList } from '../../../hooks/usePagedList';
import { clubService } from '../../../service/clubService';
import { km, num, sum } from '../../../utils/format';
import { Card } from '../../common/Card';
import { ErrorBanner } from '../../common/Feedback';
import { StatTile } from '../../common/StatTile';
import { ClubCharts } from './components/ClubCharts';
import { ClubTable } from './components/ClubTable';
import { EventTable } from './components/EventTable';
import { ClubDrawer } from './components/ClubDrawer';
import { ClubRequests } from './components/ClubRequests';
import { EventDrawer } from './components/EventDrawer';

export default function ClubsPage() {
  const stats = useApi(clubService.statistics);
  const requests = usePagedList(clubService.requests, { status: 'PENDING', keyword: '' }, 8);
  const clubs = usePagedList(clubService.search, { keyword: '', status: '', visibility: '', sortBy: 'memberCount', direction: 'desc' });
  const events = usePagedList(clubService.events, { keyword: '', status: '', type: '', phase: '' });
  const [tab, setTab] = useState('clubs');
  const [openClub, setOpenClub] = useState(null);
  const [openEvent, setOpenEvent] = useState(null);
  const reloadAll = () => {
    stats.reload();
    requests.reload();
    clubs.reload();
    events.reload();
  };
  const S = stats.data;
  const st = S?.clubsByStatus ?? {};
  const ev = S?.eventsByStatus ?? {};
  return (
    <div className="grid">
      <ErrorBanner error={stats.error} what="Thống kê CLB" />
      <div className="tiles">
        <StatTile label="CLB đang hoạt động" value={num(st.ACTIVE)} foot={`${num(st.SUSPENDED ?? 0)} tạm đình chỉ · ${num(st.DELETED ?? 0)} đã xóa`} />
        <StatTile label="Lượt thành viên" value={num(S?.totalMemberships)}
          foot={st.ACTIVE ? `trung bình ${(S.totalMemberships / st.ACTIVE).toFixed(1).replace('.', ',')} / CLB` : ''} />
        <StatTile label="Sự kiện" value={num(sum(Object.values(ev)))} foot={<><b>{num(ev.PUBLISHED ?? 0)}</b> đang công bố</>} />
        <StatTile label="Lượt tham gia sự kiện" value={num(S?.totalEventParticipants)} />
        <StatTile label="Km trong sự kiện" value={km(S?.totalEventDistanceMeters, 0)} foot="tổng quãng đường được tính" />
        <StatTile label="Yêu cầu chờ duyệt" value={num(S?.requestsByStatus?.PENDING)} foot="yêu cầu tạo CLB mới" />
      </div>
      <ClubCharts stats={S} />
      <ClubRequests list={requests} onChanged={reloadAll} />
      <Card
        title="Danh sách"
        sub="Bấm một CLB để tạm đình chỉ / mở lại / xóa; bấm một sự kiện để hủy"
        tools={
          <div className="seg-toggle" role="tablist">
            <button type="button" role="tab" aria-pressed={tab === 'clubs'} onClick={() => setTab('clubs')}>Câu lạc bộ</button>
            <button type="button" role="tab" aria-pressed={tab === 'events'} onClick={() => setTab('events')}>Sự kiện</button>
          </div>
        }
      >
        {tab === 'clubs' ? <ClubTable list={clubs} onOpen={setOpenClub} /> : <EventTable list={events} onOpen={setOpenEvent} />}
      </Card>
      {openClub ? <ClubDrawer club={openClub} onClose={() => setOpenClub(null)} onChanged={reloadAll} /> : null}
      {openEvent ? <EventDrawer event={openEvent} onClose={() => setOpenEvent(null)} onChanged={reloadAll} /> : null}
    </div>
  );
}
