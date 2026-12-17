import { dateTime, dec, num } from '../../../../utils/format';
import { HBarChart } from '../../../charts/HBarChart';
import { Meter } from '../../../charts/Meter';
import { ErrorBanner } from '../../../common/Feedback';
import { KeyValue } from '../../../common/KeyValue';
import { StatusBadge } from '../../../common/StatusBadge';

const MODEL_NAMES = {
  core_B: 'core_B (Fuzzy + XGBoost)', full_B: 'full_B', fuzzy: 'Chỉ Fuzzy', core_A: 'core_A', full_A: 'full_A',
  distance_only: 'Chỉ theo quãng đường', random: 'Ngẫu nhiên',
};
const CHECK_NAMES = { new_users: 'Người dùng mới có phản hồi', new_feedback: 'Phản hồi hợp lệ mới', days_since_last: 'Số ngày từ lần huấn luyện trước' };

/** Mô hình đang phục vụ, NDCG@3 so với mô hình đối chứng, điều kiện để job 02:00 huấn luyện lại. */
export function RankerPanel({ ranker: K, error }) {
  if (!K) return <ErrorBanner error={error} what="Bộ xếp hạng" />;
  const active = K.active;
  const ndcg = Object.entries(active?.metrics?.ndcg3_core_lopo ?? {})
    .sort((a, b) => b[1] - a[1])
    .map(([k, v]) => ({ label: MODEL_NAMES[k] ?? k, value: v, color: k === (active?.ranker ?? 'core_B') ? 'var(--s1)' : 'var(--axis)' }));
  const checks = Object.entries(K.latestJob?.checks ?? {}).filter(([, v]) => v && typeof v === 'object' && 'ok' in v);
  return (
    <div className="grid g2">
      <div>
        <KeyValue items={[
          ['Phiên bản đang chạy', <span className="mono">{K.loadedVersion ?? '—'}</span>],
          ['Trạng thái', active ? <StatusBadge group="versionStatus" value={active.status} /> : '—'],
          ['Nguồn', active?.source === 'BASELINE' ? 'Mô hình gốc của nhóm' : active?.source ?? '—'],
          ['Cấu hình', active ? `${active.ranker}, α = ${active.alpha}, ${active.nTrees} cây` : '—'],
          ['Huấn luyện trên', active?.trainedOn ? `${num(active.trainedOn.ratings)} đánh giá · ${num(active.trainedOn.sessions)} phiên · ${num(active.trainedOn.participants)} người` : '—'],
          ['Kích hoạt lúc', dateTime(active?.activatedAt)],
          ['Phản hồi hợp lệ hiện có', num(K.validFeedback)],
          ['Lịch huấn luyện lại', K.thresholds?.schedule_cron === '0 2 * * *' ? '02:00 hằng ngày (nếu đủ ngưỡng)' : K.thresholds?.schedule_cron ?? '—'],
          ['Có thể quay về', K.rollbackTo ?? 'Không có bản trước'],
        ]} />
        <h4 className="section-title" style={{ margin: '16px 0 8px' }}>Ngưỡng ở lần kiểm tra gần nhất</h4>
        {checks.length ? (
          <div className="meters">
            {checks.map(([k, v]) => (
              <Meter key={k} label={`${CHECK_NAMES[k] ?? k}: ${num(v.value)} / ${num(v.min)}`}
                percent={Math.min(100, (Number(v.value) / Number(v.min || 1)) * 100)} detail={v.ok ? 'Đạt' : 'Chưa đạt'} />
            ))}
          </div>
        ) : <div className="muted">Chưa chạy job nào.</div>}
      </div>
      <div>
        <div className="muted" style={{ fontSize: 13, marginBottom: 10 }}>
          NDCG@3 khi đánh giá chéo bỏ-một-người ({num(active?.metrics?.participants)} người, {num(active?.metrics?.sessions_core)} phiên): càng cao càng xếp
          đúng tuyến người dùng thích.
        </div>
        <HBarChart entries={ndcg} format={(v) => dec(v, 3)} />
        <div className="legend">
          <span className="k"><i className="sw" style={{ background: 'var(--s1)' }} />Mô hình đang dùng</span>
          <span className="k"><i className="sw" style={{ background: 'var(--axis)' }} />Mô hình đối chứng</span>
        </div>
      </div>
    </div>
  );
}
