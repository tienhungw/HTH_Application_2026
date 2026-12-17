import { StatusBadge } from '../../../common/StatusBadge';

/** Tình trạng từng service, suy ra từ việc API thống kê của service đó trả lời được hay không. */
export function ServiceHealth({ services, rankerVersion }) {
  return (
    <div>
      <div className="services">
        {services.map(([name, state]) => (
          <div className="service" key={name}>
            <span>{name}</span>
            {state === 'loading' ? (
              <StatusBadge tone="neutral" text="Đang kiểm tra" />
            ) : (
              <StatusBadge tone={state === 'ok' ? 'good' : 'critical'} text={state === 'ok' ? 'Hoạt động' : 'Lỗi'} />
            )}
          </div>
        ))}
      </div>
      {rankerVersion ? <div className="muted" style={{ marginTop: 12, fontSize: 12 }}>Bộ xếp hạng tuyến đang dùng: {rankerVersion}</div> : null}
    </div>
  );
}
