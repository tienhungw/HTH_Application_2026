import { Empty } from './Feedback';

/**
 * Bảng danh sách. columns: [{key, title, render(row), numeric?}]; onRowClick → dòng bấm được (Enter cũng mở).
 */
export function Table({ columns, rows, rowKey, onRowClick, emptyText }) {
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            {columns.map((c) => (
              <th key={c.key} className={c.numeric ? 'n' : undefined}>{c.title}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.length ? (
            rows.map((r) => (
              <tr
                key={rowKey(r)}
                className={onRowClick ? 'clickable' : undefined}
                tabIndex={onRowClick ? 0 : undefined}
                onClick={onRowClick ? () => onRowClick(r) : undefined}
                onKeyDown={onRowClick ? (e) => e.key === 'Enter' && onRowClick(r) : undefined}
              >
                {columns.map((c) => (
                  <td key={c.key} className={c.numeric ? 'n' : c.className}>{c.render(r)}</td>
                ))}
              </tr>
            ))
          ) : (
            <tr>
              <td colSpan={columns.length}><Empty>{emptyText ?? 'Không có dữ liệu phù hợp'}</Empty></td>
            </tr>
          )}
        </tbody>
      </table>
    </div>
  );
}
