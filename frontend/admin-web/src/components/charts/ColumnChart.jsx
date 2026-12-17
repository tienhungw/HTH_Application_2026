import { useState } from 'react';
import { useElementWidth } from '../../hooks/useElementWidth';
import { axisLabel, columnPath, labelEvery, niceScale } from '../../utils/chartScale';
import { num } from '../../utils/format';
import { Empty } from '../common/Feedback';
import { hideTip, seriesColor, showTip } from './tooltip';

/**
 * Cột một chuỗi. data: [{label, value, title?}]. Số in trên cột cao nhất và cột cuối; còn lại xem tooltip / bảng.
 */
export function ColumnChart({ data, height = 220, color = seriesColor(0), format = num, unit = '' }) {
  const [ref, W] = useElementWidth();
  const [hover, setHover] = useState(-1);
  if (!data?.length) return <Empty />;
  const m = { t: 22, r: 8, b: 26, l: 40 };
  const pw = Math.max(0, W - m.l - m.r);
  const ph = height - m.t - m.b;
  const max = Math.max(...data.map((d) => d.value || 0));
  const { top, ticks } = niceScale(max);
  const band = pw / data.length;
  const bw = Math.max(2, Math.min(24, band - 2));
  const y = (v) => m.t + ph - (v / top) * ph;
  const every = labelEvery(data.length, pw);
  const maxIdx = data.findIndex((d) => d.value === max);
  const tip = (e, d) => showTip(e, d.title ?? d.label, [{ value: `${format(d.value || 0)}${unit}`, color }]);

  return (
    <div ref={ref} className="chart" style={{ minHeight: height }}>
      {W > 0 ? (
        <svg width={W} height={height} role="img" aria-label="Biểu đồ cột">
          {ticks.map((t) => (
            <g key={t}>
              <line className={t === 0 ? 'axis-line' : 'grid-line'} x1={m.l} x2={W - m.r} y1={y(t)} y2={y(t)} />
              <text x={m.l - 6} y={y(t) + 4} textAnchor="end">{axisLabel(t)}</text>
            </g>
          ))}
          {data.map((d, i) => {
            const cx = m.l + band * i + band / 2;
            const v = d.value || 0;
            // Nhãn cuối luôn in; nhãn đều đặn bị bỏ nếu quá sát nhãn cuối
            const lastIdx = data.length - 1;
            const showLabel = i === lastIdx || (i % every === 0 && lastIdx - i >= every);
            return (
              <g key={`${d.label}-${i}`}>
                <path className={`mark${hover === i ? ' hover' : ''}`} d={columnPath(cx - bw / 2, y(v), bw, y(0) - y(v))} style={{ fill: color }} />
                <rect
                  className="hit" x={m.l + band * i} y={m.t} width={band} height={ph} tabIndex={0}
                  aria-label={`${d.title ?? d.label}: ${format(v)}${unit}`}
                  onPointerMove={(e) => { setHover(i); tip(e, d); }}
                  onFocus={(e) => { setHover(i); tip(e, d); }}
                  onPointerLeave={() => { setHover(-1); hideTip(); }}
                  onBlur={() => { setHover(-1); hideTip(); }}
                />
                {showLabel ? <text x={cx} y={height - 8} textAnchor="middle">{d.label}</text> : null}
                {(i === maxIdx || i === data.length - 1) && v > 0 ? (
                  <text className="val" x={cx} y={y(v) - 6} textAnchor="middle">{format(v)}</text>
                ) : null}
              </g>
            );
          })}
        </svg>
      ) : null}
    </div>
  );
}
