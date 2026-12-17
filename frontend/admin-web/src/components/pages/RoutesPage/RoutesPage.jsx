import { useState } from 'react';
import { useApi } from '../../../hooks/useApi';
import { usePagedList } from '../../../hooks/usePagedList';
import { routeService } from '../../../service/routeService';
import { dec, num } from '../../../utils/format';
import { label } from '../../config/labels';
import { DonutChart } from '../../charts/DonutChart';
import { HBarChart } from '../../charts/HBarChart';
import { Meter } from '../../charts/Meter';
import { seriesColor } from '../../charts/tooltip';
import { Card } from '../../common/Card';
import { Empty, ErrorBanner } from '../../common/Feedback';
import { Select } from '../../common/Select';
import { ActionDialog } from '../../common/ActionDialog';
import { Icon } from '../../common/Icon';
import { StatTile } from '../../common/StatTile';
import { JobHistory } from './components/JobHistory';
import { RankerPanel } from './components/RankerPanel';
import { VersionTable } from './components/VersionTable';

const RANGES = [['7', '7 ngày'], ['30', '30 ngày'], ['90', '90 ngày'], ['365', '365 ngày']];
const rate = (r) => (r === null || r === undefined ? '—' : `${dec(r * 100, 1)}%`);

export default function RoutesPage() {
  const [days, setDays] = useState('30');
  const stats = useApi(() => routeService.statistics(Number(days)), [days]);
  const ranker = useApi(routeService.ranker);
  const versions = useApi(() => routeService.versions({ size: 10 }));
  const jobs = usePagedList(routeService.jobs, {}, 8);
  const [dialog, setDialog] = useState(null);
  const afterRanker = () => {
    ranker.reload();
    jobs.reload();
    versions.reload();
    // Job chạy nền: xem lại kết quả sau vài giây
    setTimeout(() => { ranker.reload(); jobs.reload(); versions.reload(); }, 4000);
  };
  const rollbackTo = ranker.data?.rollbackTo;
  const S = stats.data;
  const types = Object.entries(S?.suggestionsByRouteType ?? {}).map(([k, v], i) => ({ label: label('routeType', k), value: v, color: seriesColor(i) }));
  const tags = Object.entries(S?.tagDistribution ?? {}).map(([k, v]) => ({ label: label('ratingTag', k), value: v }));
  return (
    <div className="grid">
      <div className="toolbar" style={{ marginBottom: 0 }}>
        <span className="muted">Khoảng thời gian</span>
        <Select label="Khoảng thời gian" value={days} options={RANGES} onChange={setDays} />
      </div>
      <ErrorBanner error={stats.error} what="Thống kê gợi ý tuyến" />
      <div className="tiles" style={{ opacity: stats.loading ? 0.55 : 1 }}>
        <StatTile label={`Lượt gợi ý tuyến (${days} ngày)`} value={num(S?.suggestions)} />
        <StatTile label="Thời gian trả lời trung bình" value={S?.averageElapsedMs ? `${dec(S.averageElapsedMs / 1000, 2)} s` : '—'}
          foot={S?.p95ElapsedMs ? <><b>{dec(S.p95ElapsedMs / 1000, 2)} s</b> ở p95</> : ''} />
        <StatTile label="Có tuyến được chọn" value={rate(S?.selectionRate)} foot={`${num(S?.selections)} lượt chọn`} />
        <StatTile label="Chọn đúng tuyến hạng 1" value={rate(S?.rank1SelectionRate)} foot="trong các lượt có chọn" />
        <StatTile label="Đánh giá tuyến" value={S?.averageRating ? `${dec(S.averageRating, 2)} ★` : '—'} foot={`${num(S?.ratings)} lượt đánh giá`} />
      </div>
      <div className="grid g3">
        <Card title="Kiểu tuyến được yêu cầu" sub={`${days} ngày gần nhất`}>
          {types.length ? <DonutChart entries={types} centerLabel="lượt gợi ý" /> : <Empty>Chưa có lượt gợi ý</Empty>}
        </Card>
        <Card title="Hiệu quả gợi ý" sub="Người dùng có chạy theo tuyến AI đề xuất không">
          {S ? (
            <div className="meters">
              <Meter label="Lượt gợi ý có tuyến được chọn để chạy" percent={S.selectionRate === null ? null : S.selectionRate * 100}
                detail={`${num(S.selections)} / ${num(S.suggestions)} lượt`} />
              <Meter label="Tuyến được chọn là tuyến xếp hạng 1" percent={S.rank1SelectionRate === null ? null : S.rank1SelectionRate * 100}
                detail="Độ khớp giữa xếp hạng AI và lựa chọn thực tế" />
              <Meter label="Tốc độ so với mục tiêu 5 giây" percent={S.averageElapsedMs ? Math.min(100, (5000 / S.averageElapsedMs) * 100) : null}
                detail={S.averageElapsedMs ? `trung bình ${dec(S.averageElapsedMs / 1000, 2)} s · p95 ${dec((S.p95ElapsedMs ?? 0) / 1000, 2)} s` : ''} />
            </div>
          ) : <Empty />}
        </Card>
        <Card title="Nhận xét tuyến (tag)" sub="Người chạy gắn sau buổi chạy">
          {tags.length ? <HBarChart entries={tags} sort share color={seriesColor(2)} /> : <Empty>Chưa có tag nào</Empty>}
        </Card>
      </div>
      <Card
        title="Bộ xếp hạng tuyến (AI)"
        sub="Mô hình đang phục vụ và điều kiện huấn luyện lại tự động"
        tools={
          <div className="actions">
            <button type="button" className="btn" disabled={!rollbackTo} title={rollbackTo ? `Quay về ${rollbackTo}` : 'Đang dùng mô hình gốc, không có bản trước'}
              onClick={() => setDialog('rollback')}><Icon name="undo" /> Quay về bản trước</button>
            <button type="button" className="btn primary" onClick={() => setDialog('job')}><Icon name="play" /> Chạy job huấn luyện ngay</button>
          </div>
        }
      >
        <RankerPanel ranker={ranker.data} error={ranker.error} />
      </Card>
      <div className="grid g-wide">
        <Card title="Lịch sử job huấn luyện lại" sub="Job 02:00 hằng ngày và job chạy tay"><JobHistory list={jobs} /></Card>
        <Card title="Các phiên bản mô hình" sub={versions.data ? `${num(versions.data.totalElements)} phiên bản` : ''}>
          <ErrorBanner error={versions.error} what="Phiên bản mô hình" />
          <VersionTable page={versions.data} />
        </Card>
      </div>
      {dialog === 'job' ? (
        <ActionDialog
          title="Chạy job huấn luyện lại ngay"
          message="Giống job 02:00: chưa đủ ngưỡng dữ liệu thì bỏ qua; đủ thì huấn luyện lại và chỉ thay mô hình khi NDCG@3 không kém bản đang chạy. Job chạy nền, kết quả hiện ở Lịch sử job."
          confirmText="Chạy job"
          successText="Đã bắt đầu job huấn luyện"
          onConfirm={() => routeService.runJob()}
          onDone={afterRanker}
          onClose={() => setDialog(null)}
        />
      ) : null}
      {dialog === 'rollback' ? (
        <ActionDialog
          title="Quay về phiên bản mô hình trước"
          message={`Bản đang chạy chuyển sang "Đã thay", bản ${rollbackTo} được kích hoạt và nạp lại ngay.`}
          confirmText="Quay về bản trước"
          danger
          successText="Đã quay về phiên bản trước"
          onConfirm={() => routeService.rollback()}
          onDone={afterRanker}
          onClose={() => setDialog(null)}
        />
      ) : null}
    </div>
  );
}
