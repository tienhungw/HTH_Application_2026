import { useEffect, useRef } from 'react';
import { Icon } from './Icon';

/** Ngăn chi tiết trượt từ phải; Esc hoặc bấm nền để đóng. Đang mở thì tạm dừng "Tự làm mới". */
export function Drawer({ title, onClose, children, wide = false }) {
  const closeRef = useRef(null);
  // onClose thường là hàm mới mỗi lần trang cha render: giữ trong ref để không gắn lại sự kiện / lấy lại focus
  const onCloseRef = useRef(onClose);
  useEffect(() => {
    onCloseRef.current = onClose;
  }, [onClose]);
  useEffect(() => {
    const onKey = (e) => e.key === 'Escape' && onCloseRef.current();
    document.addEventListener('keydown', onKey);
    // Chỉ đưa focus vào ngăn lúc mở; không giành focus khỏi ô đang gõ khi trang cha render lại
    closeRef.current?.focus();
    return () => document.removeEventListener('keydown', onKey);
  }, []);
  return (
    <>
      <div className="drawer-bg" onClick={() => onCloseRef.current()} />
      <aside className={`drawer${wide ? ' wide' : ''}`} role="dialog" aria-modal="true" aria-label={title} data-drawer-open>
        <header>
          <h3>{title}</h3>
          <div style={{ flex: 1 }} />
          <button ref={closeRef} className="btn ghost" type="button" onClick={() => onCloseRef.current()} aria-label="Đóng">
            <Icon name="close" />
          </button>
        </header>
        <div className="body">{children}</div>
      </aside>
    </>
  );
}
