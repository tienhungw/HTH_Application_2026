import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useApi } from '../../../hooks/useApi';
import { usePagedList } from '../../../hooks/usePagedList';
import { reportService } from '../../../service/reportService';
import { monthLabel, num, share, vnDate } from '../../../utils/format';
import { LABELS, label } from '../../config/labels';
import { ColumnChart } from '../../charts/ColumnChart';
import { DonutChart } from '../../charts/DonutChart';
import { HBarChart } from '../../charts/HBarChart';
import { seriesColor } from '../../charts/tooltip';
import { Card } from '../../common/Card';
import { ErrorBanner } from '../../common/Feedback';
import { StatTile } from '../../common/StatTile';
import { ReportDrawer } from './components/ReportDrawer';
import { ReportTable } from './components/ReportTable';

export default function ReportsPage() {
  const [params] = useSearchParams();
  const stats = useApi(reportService.statistics);
  const list = usePagedList(reportService.search, { keyword: '', type: '', status: params.get('status') ?? '' });
  const [open, setOpen] = useState(null);
  const S = stats.data;
  const st = S?.byStatus ?? {};
  const statuses = Object.keys(LABELS.reportStatus).map((k, i) => ({ label: label('reportStatus', k), value: st[k] ?? 0, color: seriesColor(i) }));
  const types = Object.keys(LABELS.reportType).map((k) => ({ label: label('reportType', k), value: S?.byType?.[k] ?? 0 }));
  const months = S?.byMonth ?? [];
  return (
    <div className="grid">
      <ErrorBanner error={stats.error} what="Thống kê phản hồi" />
      <div className="tiles">
        <StatTile label="Tổng phản hồi / báo cáo" value={num(S?.total)} />
        <StatTile label="Chờ xử lý" value={num(st.PENDING)} />
        <StatTile label="Đang xử lý" value={num(st.IN_PROGRESS)} />
        <StatTile label="Đã giải quyết" value={num(st.RESOLVED)} foot={S?.total ? `${share(st.RESOLVED ?? 0, S.total, 0)} tổng số` : ''} />
        <StatTile label="Từ chối" value={num(st.REJECTED)} />
        <StatTile label="Còn mở" value={num((st.PENDING ?? 0) + (st.IN_PROGRESS ?? 0))} foot="chờ + đang xử lý" />
      </div>
      <div className="grid g3">
        <Card title="Theo trạng thái" sub="Tiến độ xử lý"><DonutChart entries={statuses} centerLabel="phản hồi" /></Card>
        <Card title="Theo loại" sub="Góp ý, khiếu nại, báo cáo vi phạm" table={{ columns: ['Loại', 'Số lượng'], rows: types.map((x) => [x.label, num(x.value)]) }}>
          <HBarChart entries={types} share sort color={seriesColor(1)} />
        </Card>
        <Card title="Theo tháng" sub="12 tháng gần nhất" table={{ columns: ['Tháng', 'Số phản hồi'], rows: months.map((m) => [vnDate(m.month), num(m.count)]) }}>
          <ColumnChart data={months.map((m) => ({ label: monthLabel(m.month), title: `Tháng ${vnDate(m.month)}`, value: m.count }))} color={seriesColor(4)} unit=" phản hồi" />
        </Card>
      </div>
      <Card title="Danh sách phản hồi" sub="Mặc định: việc còn mở lên trước, chờ lâu nhất trước. Bấm để xem nội dung và xử lý.">
        <ReportTable list={list} onOpen={setOpen} />
      </Card>
      {open ? <ReportDrawer report={open} onClose={() => setOpen(null)} onChanged={() => { list.reload(); stats.reload(); }} /> : null}
    </div>
  );
}
