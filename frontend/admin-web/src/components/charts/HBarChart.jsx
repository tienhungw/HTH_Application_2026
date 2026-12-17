import { num, share as shareOf } from '../../utils/format';
import { Empty } from '../common/Feedback';
import { hideTip, seriesColor, showTip } from './tooltip';

/** Thanh ngang so sánh độ lớn giữa các mục (một màu), giá trị ở đầu thanh, kèm tỉ lệ nếu share. */
export function HBarChart({ entries, color = seriesColor(0), format = num, share = false, sort = false }) {
  const list = sort ? [...entries].sort((a, b) => b.value - a.value) : entries;
  if (!list.length) return <Empty />;
  const max = Math.max(...list.map((e) => e.value || 0), 1e-9);
  const total = list.reduce((a, e) => a + (e.value || 0), 0);
  return (
    <div className="hbars chart">
      {list.map((e) => {
        const w = ((e.value || 0) / max) * 100;
        const c = e.color ?? color;
        const tip = (ev) => showTip(ev, e.label, [{ value: format(e.value), label: share ? shareOf(e.value, total) : '', color: c }]);
        return (
          <div className="hbar" key={e.label} tabIndex={0} aria-label={`${e.label}: ${format(e.value)}`}
            onPointerMove={tip} onFocus={tip} onPointerLeave={hideTip} onBlur={hideTip}>
            <div className="name" title={e.label}>{e.label}</div>
            <div className="track">
              <div className={`bar${e.value ? '' : ' zero'}`} style={{ width: `${Math.max(w * 0.78, 0.8)}%`, background: c }} />
              <span className="v">
                {format(e.value)}
                {share && total ? <small>{shareOf(e.value, total, 0)}</small> : null}
              </span>
            </div>
          </div>
        );
      })}
    </div>
  );
}
