import { projectTrack } from '../../utils/geo';

/** Tuyến gợi ý (xám, dày) + đường đã chạy (xanh 2px), điểm đầu / cuối; không cần bản đồ nền. */
export function TrackPreview({ route, track }) {
  const W = 460;
  const H = 260;
  const proj = projectTrack([route ?? [], track ?? []], W, H);
  if (!proj) return <div className="muted">Không có dữ liệu GPS.</div>;
  const start = track?.length ? proj.point(track[0]) : null;
  const end = track?.length ? proj.point(track.at(-1)) : null;
  return (
    <div>
      <svg viewBox={`0 0 ${W} ${H}`} width="100%" role="img" aria-label="Đường chạy" className="track-svg">
        {route?.length > 1 ? <path d={proj.path(route)} className="track-route" /> : null}
        {track?.length > 1 ? <path d={proj.path(track)} className="track-run" /> : null}
        {start ? <circle cx={start[0]} cy={start[1]} r={5} className="track-start" /> : null}
        {end ? <circle cx={end[0]} cy={end[1]} r={5} className="track-end" /> : null}
      </svg>
      <div className="legend">
        <span className="k"><i className="sw" style={{ background: 'var(--axis)' }} />Tuyến gợi ý</span>
        <span className="k"><i className="sw" style={{ background: 'var(--s1)' }} />Đường đã chạy</span>
        <span className="k"><i className="sw round" style={{ background: 'var(--good)' }} />Bắt đầu</span>
        <span className="k"><i className="sw round" style={{ background: 'var(--critical)' }} />Kết thúc</span>
      </div>
    </div>
  );
}
