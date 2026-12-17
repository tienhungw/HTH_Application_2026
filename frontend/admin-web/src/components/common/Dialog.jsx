import { useEffect, useRef } from 'react';
import { Icon } from './Icon';

/**
 * Hộp thoại giữa màn hình, nằm trên cả ngăn chi tiết. Esc hoặc bấm nền để đóng (trừ khi đang gửi).
 * footer: các nút hành động ở chân hộp thoại.
 */
export function Dialog({ title, onClose, children, footer, busy = false, wide = false }) {
  const boxRef = useRef(null);
  useEffect(() => {
    const onKey = (e) => {
      if (e.key === 'Escape' && !busy) {
        e.stopPropagation();
        onClose();
      }
    };
    document.addEventListener('keydown', onKey, true);
    return () => document.removeEventListener('keydown', onKey, true);
  }, [onClose, busy]);
  useEffect(() => {
    // Đưa con trỏ vào ô nhập đầu tiên (hoặc chính hộp thoại) để dùng được bằng bàn phím
    const first = boxRef.current?.querySelector('input:not([type=hidden]), textarea, select');
    (first ?? boxRef.current)?.focus();
  }, []);
  return (
    <div className="dialog-bg" onMouseDown={(e) => e.target === e.currentTarget && !busy && onClose()} data-drawer-open>
      <div ref={boxRef} className={`dialog${wide ? ' wide' : ''}`} role="dialog" aria-modal="true" aria-label={title} tabIndex={-1}>
        <header>
          <h3>{title}</h3>
          <button className="btn ghost" type="button" onClick={onClose} disabled={busy} aria-label="Đóng">
            <Icon name="close" />
          </button>
        </header>
        <div className="dialog-body">{children}</div>
        {footer ? <footer>{footer}</footer> : null}
      </div>
    </div>
  );
}
