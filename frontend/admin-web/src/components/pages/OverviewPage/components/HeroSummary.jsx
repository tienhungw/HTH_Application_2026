import { dec, num } from '../../../../utils/format';

/** Con số chính của trang (tổng km toàn hệ thống) + các số phụ. */
export function HeroSummary({ runs, users, clubs, devices }) {
  const facts = [
    [num(runs?.totalRuns), 'buổi chạy đã kết thúc'],
    [num(runs?.activeRunsNow), 'đang chạy ngay lúc này'],
    [num(users?.totalUsers), 'người dùng'],
    [num(clubs?.clubsByStatus?.ACTIVE), 'CLB đang hoạt động'],
    [devices ? `${num(devices.onlineDevices)} / ${num(devices.totalDevices)}` : '—', 'thiết bị đang trực tuyến'],
    [runs?.averageRating ? `${dec(runs.averageRating, 2)} ★` : '—', 'điểm đánh giá buổi chạy'],
  ];
  return (
    <section className="hero">
      <div>
        <div className="big">
          {runs ? dec(runs.totalDistanceMeters / 1000, 0) : '—'}
          <small>km</small>
        </div>
        <div className="cap">Tổng quãng đường người dùng đã chạy trên toàn hệ thống</div>
      </div>
      <div className="facts">
        {facts.map(([v, t]) => (
          <div key={t}>
            <b>{v}</b>
            <span>{t}</span>
          </div>
        ))}
      </div>
    </section>
  );
}
