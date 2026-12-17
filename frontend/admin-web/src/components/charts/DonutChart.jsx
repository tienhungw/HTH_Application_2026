import { useState } from 'react';
import { arcPath } from '../../utils/chartScale';
import { num, share } from '../../utils/format';
import { hideTip, seriesColor, showTip } from './tooltip';

/**
 * Vành khuyên cho một tổng chia phần (≤ 6 phần). Màu theo slot của khóa (không đổi khi một phần bằng 0);
 * khe 2px giữa các phần; chú giải luôn có số và tỉ lệ.
 */
export function DonutChart({ entries, format = num, center, centerLabel = 'tổng' }) {
  const [hover, setHover] = useState(-1);
  const items = entries.map((e, i) => ({ ...e, color: e.color ?? seriesColor(i) }));
  const total = items.reduce((a, e) => a + (e.value || 0), 0);
  const S = 160;
  const R = 64;
  const live = items.filter((e) => e.value > 0);
  const sweeps = live.map((e) => (e.value / total) * Math.PI * 2);
  const arcs = live.map((e, i) => {
    const start = sweeps.slice(0, i).reduce((a, b) => a + b, 0);
    const sweep = sweeps[i];
    const gap = live.length > 1 ? Math.min(0.035, sweep / 3) : 0;
    const d = sweep >= Math.PI * 2 - 1e-6 ? null : arcPath(S / 2, S / 2, R, start + gap / 2, start + sweep - gap / 2);
    return { ...e, d };
  });

  return (
    <div className="donut-wrap chart">
      <svg width={S} height={S} viewBox={`0 0 ${S} ${S}`} role="img" aria-label={`${centerLabel}: ${format(total)}`}>
        <circle cx={S / 2} cy={S / 2} r={R} style={{ fill: 'none', stroke: 'var(--surface-2)', strokeWidth: 20 }} />
        {arcs.map((a, i) => {
          const props = {
            className: `mark${hover === i ? ' hover' : ''}`,
            style: { fill: 'none', stroke: a.color, strokeWidth: 20 },
            tabIndex: 0,
            'aria-label': `${a.label}: ${format(a.value)} (${share(a.value, total)})`,
            onPointerMove: (e) => {
              setHover(i);
              showTip(e, a.label, [{ value: format(a.value), label: share(a.value, total), color: a.color }]);
            },
            onFocus: (e) => {
              setHover(i);
              showTip(e, a.label, [{ value: format(a.value), label: share(a.value, total), color: a.color }]);
            },
            onPointerLeave: () => { setHover(-1); hideTip(); },
            onBlur: () => { setHover(-1); hideTip(); },
          };
          return a.d ? <path key={a.label} d={a.d} {...props} /> : <circle key={a.label} cx={S / 2} cy={S / 2} r={R} {...props} />;
        })}
        <text x={S / 2} y={S / 2 + 2} textAnchor="middle" className="donut-total">{center ?? format(total)}</text>
        <text x={S / 2} y={S / 2 + 20} textAnchor="middle">{centerLabel}</text>
      </svg>
      <div className="legend">
        {items.map((e) => (
          <div className="k" key={e.label}>
            <i className="sw" style={{ background: e.color }} />
            <span>{e.label}</span>
            <b className="num">{format(e.value)}</b>
            <span className="pct num">{share(e.value, total)}</span>
          </div>
        ))}
      </div>
    </div>
  );
}
