import { dec } from '../../utils/format';

/** Thanh tỉ lệ: phần đạt trên nền nhạt cùng tông. percent null → "—". */
export function Meter({ label, percent, detail }) {
  const p = Math.max(0, Math.min(100, percent ?? 0));
  return (
    <div className="meter">
      <div className="row">
        <span>{label}</span>
        <b>{percent === null || percent === undefined ? '—' : `${dec(percent, 1)}%`}</b>
      </div>
      <div className="track" role="meter" aria-valuemin={0} aria-valuemax={100} aria-valuenow={p} aria-label={label}>
        <div className="fill" style={{ width: `${p}%` }} />
      </div>
      {detail ? <div className="detail">{detail}</div> : null}
    </div>
  );
}
