import { num } from '../../utils/format';

/** Phân trang ở server (PageResponse: page, totalPages, totalElements, hasNext). */
export function Pager({ page, onChange }) {
  if (!page) return null;
  if (page.totalPages <= 1) return <div className="pager">{num(page.totalElements)} mục</div>;
  return (
    <div className="pager">
      <span>
        Trang {num(page.page + 1)} / {num(page.totalPages)} · {num(page.totalElements)} mục
      </span>
      <button className="btn" type="button" disabled={page.page <= 0} onClick={() => onChange(page.page - 1)}>‹ Trước</button>
      <button className="btn" type="button" disabled={!page.hasNext} onClick={() => onChange(page.page + 1)}>Sau ›</button>
    </div>
  );
}
