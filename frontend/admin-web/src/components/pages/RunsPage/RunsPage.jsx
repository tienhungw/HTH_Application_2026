import { useState } from 'react';
import { useApi } from '../../../hooks/useApi';
import { usePagedList } from '../../../hooks/usePagedList';
import { runService } from '../../../service/runService';
import { dec, km, num, sum } from '../../../utils/format';
import { Card } from '../../common/Card';
import { ErrorBanner } from '../../common/Feedback';
import { StatTile } from '../../common/StatTile';
import { FlaggedRunDrawer } from './components/FlaggedRunDrawer';
import { FlaggedRunTable } from './components/FlaggedRunTable';
import { RunCharts } from './components/RunCharts';

export default function RunsPage() {
  const stats = useApi(runService.statistics);
  const list = usePagedList(runService.flagged, { status: 'SUSPECTED', reason: '' });
  const [openId, setOpenId] = useState(null);
  const S = stats.data;
  const days = S?.runsLast30Days ?? [];
  const ratingCount = sum(Object.values(S?.ratingDistribution ?? {}));
  return (
    <div className="grid">
      <ErrorBanner error={stats.error} what="Thống kê buổi chạy" />
      <div className="tiles">
        <StatTile label="Buổi chạy đã kết thúc" value={num(S?.totalRuns)} foot={<><b>{num(S?.countedRuns)}</b> buổi được tính thành tích</>} />
        <StatTile label="Tổng quãng đường" value={km(S?.totalDistanceMeters, 0)} foot={S?.totalRuns ? `trung bình ${km(S.totalDistanceMeters / S.totalRuns, 2)} / buổi` : ''} />
        <StatTile label="Đang chạy lúc này" value={num(S?.activeRunsNow)} />
        <StatTile label="30 ngày gần nhất" value={`${num(sum(days, (d) => d.runCount))} buổi`} foot={<><b>{km(sum(days, (d) => d.distanceMeters), 0)}</b> quãng đường</>} />
        <StatTile label="Đánh giá trung bình" value={S?.averageRating ? `${dec(S.averageRating, 2)} ★` : '—'} foot={`${num(ratingCount)} lượt đánh giá`} />
        <StatTile label="Bị gắn cờ 30 ngày" value={num(S?.flaggedRunsLast30Days)} foot="nghi gian lận GPS" />
      </div>
      <RunCharts stats={S} />
      <Card title="Buổi chạy bị gắn cờ" sub="Bấm một dòng để xem đường chạy, các đoạn bị gắn cờ và kết luận hợp lệ / gian lận">
        <FlaggedRunTable list={list} onOpen={(x) => setOpenId(x.runId)} />
      </Card>
      {openId ? (
        <FlaggedRunDrawer runId={openId} onClose={() => setOpenId(null)} onChanged={() => { list.reload(); stats.reload(); }} />
      ) : null}
    </div>
  );
}
