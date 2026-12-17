import { dec, monthLabel, num, vnDate } from '../../../../utils/format';
import { LABELS, label } from '../../../config/labels';
import { ColumnChart } from '../../../charts/ColumnChart';
import { DonutChart } from '../../../charts/DonutChart';
import { HBarChart } from '../../../charts/HBarChart';
import { Meter } from '../../../charts/Meter';
import { SegmentedBar } from '../../../charts/SegmentedBar';
import { seriesColor } from '../../../charts/tooltip';
import { Card } from '../../../common/Card';

export function UserCharts({ stats: S }) {
  const genders = ['MALE', 'FEMALE', 'OTHER', 'UNKNOWN'].map((k, i) => ({ label: label('gender', k), value: S?.genderDistribution?.[k] ?? 0, color: seriesColor(i) }));
  const ages = Object.keys(LABELS.age).map((k) => ({ label: label('age', k), value: S?.ageGroups?.[k] ?? 0 }));
  const statuses = [
    { label: 'Hoạt động', value: S?.activeUsers ?? 0, color: 'var(--good)' },
    { label: 'Chờ xác minh', value: S?.pendingUsers ?? 0, color: 'var(--warning)', darkInk: true },
    { label: 'Bị khóa', value: S?.lockedUsers ?? 0, color: 'var(--critical)' },
  ];
  const months = S?.newUsersByMonth ?? [];
  return (
    <>
      <div className="grid g3">
        <Card title="Giới tính" sub="Theo hồ sơ người dùng" table={{ columns: ['Giới tính', 'Số người'], rows: genders.map((x) => [x.label, num(x.value)]) }}>
          <DonutChart entries={genders} centerLabel="người dùng" />
        </Card>
        <Card title="Nhóm tuổi" sub="Tính từ ngày sinh" table={{ columns: ['Nhóm tuổi', 'Số người'], rows: ages.map((x) => [x.label, num(x.value)]) }}>
          <HBarChart entries={ages} share />
        </Card>
        <Card title="Trạng thái & onboarding" sub="Tỉ lệ hoàn tất thiết lập hồ sơ">
          <div className="meters">
            <Meter label="Hoàn tất onboarding" percent={S ? Number(S.onboardingCompletionRate) : null}
              detail={S ? `${num(S.onboardingCompletedUsers)} / ${num(S.totalUsers)} người dùng` : ''} />
            <div>
              <div className="muted" style={{ fontSize: 13, marginBottom: 8 }}>Trạng thái tài khoản</div>
              <SegmentedBar entries={statuses} />
            </div>
          </div>
        </Card>
      </div>
      <Card title="Người dùng mới theo tháng" sub={S ? `12 tháng gần nhất · tỉ lệ onboarding ${dec(S.onboardingCompletionRate, 1)}%` : '12 tháng gần nhất'}
        table={{ columns: ['Tháng', 'Người dùng mới'], rows: months.map((m) => [vnDate(m.month), num(m.count)]) }}>
        <ColumnChart data={months.map((m) => ({ label: monthLabel(m.month), title: `Tháng ${vnDate(m.month)}`, value: m.count }))} color={seriesColor(2)} unit=" người" />
      </Card>
    </>
  );
}
