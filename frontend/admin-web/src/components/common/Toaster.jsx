import { actions, useStore } from '../../store';
import { Icon } from './Icon';

const ICONS = { good: 'check', critical: 'x', warning: 'alert' };

/** Thông báo kết quả thao tác ở góc dưới phải; trình đọc màn hình đọc qua aria-live. */
export function Toaster() {
  const toasts = useStore((s) => s.toasts);
  return (
    <div className="toaster" aria-live="polite" role="status">
      {toasts.map((t) => (
        <div key={t.id} className={`toast ${t.tone}`}>
          <Icon name={ICONS[t.tone] ?? 'dot'} />
          <span>{t.text}</span>
          <button type="button" className="btn ghost" aria-label="Đóng thông báo" onClick={() => actions.dismissToast(t.id)}>
            <Icon name="close" size={14} />
          </button>
        </div>
      ))}
    </div>
  );
}
