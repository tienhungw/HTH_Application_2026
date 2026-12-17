import { dayLabel, dec, num, sum, vnDate } from '../../../../utils/format';
import { LABELS, label } from '../../../config/labels';
import { AreaChart } from '../../../charts/AreaChart';
import { ColumnChart } from '../../../charts/ColumnChart';
import { DonutChart } from '../../../charts/DonutChart';
import { HBarChart } from '../../../charts/HBarChart';
import { SegmentedBar } from '../../../charts/SegmentedBar';
import { seriesColor } from '../../../charts/tooltip';
import { Card } from '../../../common/Card';

export function RunCharts({ stats: S }) {
  const days = S?.runsLast30Days ?? [];
  const finish = Object.keys(LABELS.finishReason).map((k, i) => ({ label: label('finishReason', k), value: S?.finishReasons?.[k] ?? 0, color: seriesColor(i) }));
  const ratings = [5, 4, 3, 2, 1].map((n) => ({ label: `${n} ★`, value: S?.ratingDistribution?.[n] ?? 0 }));
  const outcomes = Object.keys(LABELS.alertOutcome).map((k, i) => ({
    label: label('alertOutcome', k), value: S?.alertOutcomesLast30Days?.[k] ?? 0, color: seriesColor(i), darkInk: i === 3,
  }));
  const sos = Object.keys(LABELS.sosSource).map((k, i) => ({ label: label('sosSource', k), value: S?.sosSourcesLast30Days?.[k] ?? 0, color: seriesColor(i) }));
  const reasons = Object.keys(LABELS.integrityReason).map((k) => ({ label: label('integrityReason', k), value: S?.flaggedRunsByReasonLast30Days?.[k] ?? 0 }));
  return (
    <>
      <div className="grid g2">
        <Card title="Quãng đường mỗi ngày" sub="30 ngày gần nhất (km)"
          table={{ columns: ['Ngày', 'Buổi chạy', 'Quãng đường (km)'], rows: days.map((d) => [vnDate(d.label), num(d.runCount), dec(d.distanceMeters / 1000, 1)]) }}>
          <AreaChart data={days.map((d) => ({ label: dayLabel(d.label), title: vnDate(d.label), value: d.distanceMeters / 1000 }))} format={(v) => dec(v, 1)} unit=" km" />
        </Card>
        <Card title="Số buổi chạy mỗi ngày" sub={`30 ngày gần nhất · ${num(sum(days, (d) => d.runCount))} buổi`}>
          <ColumnChart data={days.map((d) => ({ label: dayLabel(d.label), title: vnDate(d.label), value: d.runCount }))} unit=" buổi" />
        </Card>
      </div>
      <div className="grid g2">
        <Card title="Cách buổi chạy kết thúc" sub="Toàn bộ buổi đã kết thúc" table={{ columns: ['Lý do', 'Số buổi'], rows: finish.map((x) => [x.label, num(x.value)]) }}>
          <DonutChart entries={finish} centerLabel="buổi" />
        </Card>
        <Card title="Phân bố điểm đánh giá" sub={S?.averageRating ? `Trung bình ${dec(S.averageRating, 2)} / 5` : 'Người chạy tự chấm sau buổi chạy'}>
          <HBarChart entries={ratings} share color={seriesColor(3)} />
        </Card>
      </div>
      <div className="grid g3">
        <Card title="Cảnh báo nhịp tim" sub={`${num(S?.heartRateAlertsLast30Days)} cảnh báo trong 30 ngày — người chạy phản hồi ra sao`}
          table={{ columns: ['Kết quả', 'Số cảnh báo'], rows: outcomes.map((x) => [x.label, num(x.value)]) }}>
          <SegmentedBar entries={outcomes} />
        </Card>
        <Card title="SOS khẩn cấp" sub={`${num(S?.sosLast30Days)} lần trong 30 ngày (SMS cho người thân)`}>
          <DonutChart entries={sos} centerLabel="lần SOS" />
        </Card>
        <Card title="Lý do gắn cờ gian lận" sub="30 ngày; một buổi có thể nhiều lý do">
          <HBarChart entries={reasons} sort color={seriesColor(7)} />
        </Card>
      </div>
    </>
  );
}
