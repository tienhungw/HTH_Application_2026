import { monthLabel, num, vnDate } from '../../../../utils/format';
import { LABELS, label } from '../../../config/labels';
import { ColumnChart } from '../../../charts/ColumnChart';
import { DonutChart } from '../../../charts/DonutChart';
import { HBarChart } from '../../../charts/HBarChart';
import { SegmentedBar } from '../../../charts/SegmentedBar';
import { seriesColor } from '../../../charts/tooltip';
import { Card } from '../../../common/Card';

export function ClubCharts({ stats: S }) {
  const vis = ['PUBLIC', 'PRIVATE'].map((k, i) => ({ label: label('visibility', k), value: S?.clubsByVisibility?.[k] ?? 0, color: seriesColor(i) }));
  const req = Object.keys(LABELS.requestStatus).map((k, i) => ({ label: label('requestStatus', k), value: S?.requestsByStatus?.[k] ?? 0, color: seriesColor(i), darkInk: i === 3 }));
  const evStatus = Object.keys(LABELS.eventStatus).map((k) => ({ label: label('eventStatus', k), value: S?.eventsByStatus?.[k] ?? 0 }));
  const evType = Object.keys(LABELS.eventType).map((k, i) => ({ label: label('eventType', k), value: S?.eventsByType?.[k] ?? 0, color: seriesColor(i) }));
  const months = S?.newClubsByMonth ?? [];
  return (
    <>
      <div className="grid g3">
        <Card title="CLB công khai / riêng tư" sub="CLB chưa bị xóa"><DonutChart entries={vis} centerLabel="CLB" /></Card>
        <Card title="Yêu cầu tạo CLB" sub="Theo kết quả duyệt" table={{ columns: ['Trạng thái', 'Số yêu cầu'], rows: req.map((x) => [x.label, num(x.value)]) }}>
          <SegmentedBar entries={req} />
        </Card>
        <Card title="Loại sự kiện" sub="Mọi sự kiện đã tạo"><DonutChart entries={evType} centerLabel="sự kiện" /></Card>
      </div>
      <div className="grid g3">
        <Card title="CLB mới theo tháng" sub="12 tháng gần nhất" table={{ columns: ['Tháng', 'CLB mới'], rows: months.map((m) => [vnDate(m.month), num(m.count)]) }}>
          <ColumnChart data={months.map((m) => ({ label: monthLabel(m.month), title: `Tháng ${vnDate(m.month)}`, value: m.count }))} color={seriesColor(5)} unit=" CLB" />
        </Card>
        <Card title="Trạng thái sự kiện" sub="Mọi CLB"><HBarChart entries={evStatus} share /></Card>
        <Card title="CLB nhiều sự kiện nhất" sub="Theo số sự kiện đã công bố">
          <HBarChart entries={(S?.topClubsByEvents ?? []).map((c) => ({ label: c.name, value: c.publishedEventCount }))} color={seriesColor(2)} />
        </Card>
      </div>
    </>
  );
}
