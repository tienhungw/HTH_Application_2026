import { useState } from 'react';
import { useElementWidth } from '../../hooks/useElementWidth';
import { axisLabel, labelEvery, niceScale } from '../../utils/chartScale';
import { num } from '../../utils/format';
import { Empty } from '../common/Feedback';
import { hideTip, seriesColor, showTip } from './tooltip';

/**
 * Đường 2px + vùng tô 10%, một chuỗi. Đường dóng dọc bám điểm gần nhất khi di chuột; phím ← → khi focus.
 */
export function AreaChart({ data, height = 220, color = seriesColor(0), format = num, unit = '' }) {
  const [ref, W] = useElementWidth();
  const [cur, setCur] = useState(-1);
  if (!data?.length) return <Empty />;
  const m = { t: 22, r: 44, b: 26, l: 40 };
  const pw = Math.max(0, W - m.l - m.r);
  const ph = height - m.t - m.b;
  const { top, ticks } = niceScale(Math.max(...data.map((d) => d.value || 0)));
  const last = data.length - 1;
  const x = (i) => m.l + (last === 0 ? pw / 2 : (i / last) * pw);
  const y = (v) => m.t + ph - ((v || 0) / top) * ph;
  const line = data.map((d, i) => `${i ? 'L' : 'M'}${x(i).toFixed(1)},${y(d.value).toFixed(1)}`).join('');
  const every = labelEvery(data.length, pw);

  const focusAt = (i, evt, svg) => {
    const idx = Math.max(0, Math.min(last, i));
    setCur(idx);
    const d = data[idx];
    const r = svg.getBoundingClientRect();
    const ev = evt?.clientX !== undefined ? evt : { clientX: r.left + x(idx), clientY: r.top + y(d.value) };
    showTip(ev, d.title ?? d.label, [{ value: `${format(d.value || 0)}${unit}`, color }]);
  };
  const leave = () => {
    setCur(-1);
    hideTip();
  };

  return (
    <div ref={ref} className="chart" style={{ minHeight: height }}>
      {W > 0 ? (
        <svg width={W} height={height} role="img" aria-label="Biểu đồ đường">
          {ticks.map((t) => (
            <g key={t}>
              <line className={t === 0 ? 'axis-line' : 'grid-line'} x1={m.l} x2={W - m.r} y1={y(t)} y2={y(t)} />
              <text x={m.l - 6} y={y(t) + 4} textAnchor="end">{axisLabel(t)}</text>
            </g>
          ))}
          <path d={`${line}L${x(last)},${y(0)}L${x(0)},${y(0)}Z`} style={{ fill: color, opacity: 0.1 }} />
          <path d={line} style={{ fill: 'none', stroke: color, strokeWidth: 2, strokeLinejoin: 'round', strokeLinecap: 'round' }} />
          {data.map((d, i) => (i % every === 0 ? <text key={i} x={x(i)} y={height - 8} textAnchor="middle">{d.label}</text> : null))}
          <circle cx={x(last)} cy={y(data[last].value)} r={4} style={{ fill: color, stroke: 'var(--surface)', strokeWidth: 2 }} />
          <text className="val" x={x(last) + 8} y={y(data[last].value) + 4}>{format(data[last].value)}</text>
          {cur >= 0 ? (
            <>
              <line className="crosshair" x1={x(cur)} x2={x(cur)} y1={m.t} y2={m.t + ph} />
              <circle cx={x(cur)} cy={y(data[cur].value)} r={5} style={{ fill: color, stroke: 'var(--surface)', strokeWidth: 2, pointerEvents: 'none' }} />
            </>
          ) : null}
          <rect
            className="hit" x={m.l - 4} y={m.t} width={pw + 8} height={ph} tabIndex={0}
            aria-label="Di chuột hoặc dùng phím mũi tên để xem từng mốc"
            onPointerMove={(e) => {
              const svg = e.currentTarget.ownerSVGElement;
              const px = e.clientX - svg.getBoundingClientRect().left;
              focusAt(last === 0 ? 0 : Math.round(((px - m.l) / pw) * last), e, svg);
            }}
            onFocus={(e) => focusAt(cur < 0 ? last : cur, null, e.currentTarget.ownerSVGElement)}
            onKeyDown={(e) => {
              if (e.key === 'ArrowLeft') focusAt(cur - 1, null, e.currentTarget.ownerSVGElement);
              if (e.key === 'ArrowRight') focusAt(cur + 1, null, e.currentTarget.ownerSVGElement);
            }}
            onPointerLeave={leave}
            onBlur={leave}
          />
        </svg>
      ) : null}
    </div>
  );
}
