import { useLayoutEffect, useRef } from 'react';
import { num, share } from '../../utils/format';
import { Empty } from '../common/Feedback';
import { hideTip, seriesColor, showTip } from './tooltip';

/**
 * Thanh chia phần cao 28px (một tổng, nhiều phần): tỉ lệ in trong khối nếu vừa, khối hẹp thì bỏ chữ
 * (số vẫn có trong tooltip, chú giải và bảng). darkInk: khối nền sáng (vàng) dùng chữ đen.
 */
export function SegmentedBar({ entries, format = num }) {
  const ref = useRef(null);
  const items = entries.map((e, i) => ({ ...e, color: e.color ?? seriesColor(i) }));
  const total = items.reduce((a, e) => a + (e.value || 0), 0);
  useLayoutEffect(() => {
    ref.current?.querySelectorAll('[data-seg]').forEach((b) => {
      b.classList.toggle('no-text', b.scrollWidth > b.clientWidth + 1);
    });
  });
  if (!total) return <Empty />;
  return (
    <div className="chart">
      <div className="segbar" ref={ref} role="img" aria-label={items.map((e) => `${e.label} ${format(e.value)}`).join(', ')}>
        {items.filter((e) => e.value > 0).map((e) => {
          const tip = (ev) => showTip(ev, e.label, [{ value: format(e.value), label: share(e.value, total), color: e.color }]);
          return (
            <div key={e.label} data-seg className={e.darkInk ? 'dark-ink' : undefined} style={{ flex: `${e.value} 1 0`, background: e.color }} tabIndex={0}
              onPointerMove={tip} onFocus={tip} onPointerLeave={hideTip} onBlur={hideTip}>
              <span>{share(e.value, total, 0)}</span>
            </div>
          );
        })}
      </div>
      <div className="legend">
        {items.map((e) => (
          <span className="k" key={e.label}>
            <i className="sw" style={{ background: e.color }} />
            {e.label} <b>{format(e.value)}</b>
          </span>
        ))}
      </div>
    </div>
  );
}
