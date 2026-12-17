import { StatusBadge } from './StatusBadge';

export function ErrorBanner({ error, what }) {
  if (!error) return null;
  return (
    <div className="banner" role="alert">
      <StatusBadge tone="critical" text="Lỗi" />
      <span>{what}: {error.message || 'lỗi không xác định'}</span>
    </div>
  );
}

export function Loading({ text = 'Đang tải số liệu…' }) {
  return (
    <div className="banner">
      <div className="spin" />
      {text}
    </div>
  );
}

export function Empty({ children = 'Chưa có dữ liệu' }) {
  return <div className="empty">{children}</div>;
}
