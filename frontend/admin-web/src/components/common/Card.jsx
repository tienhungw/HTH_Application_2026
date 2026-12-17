import { useState } from 'react';
import { DataTable } from './DataTable';

/**
 * Thẻ nội dung. Có `table` ({columns, rows}) thì thêm nút Biểu đồ / Bảng: bảng là cách đọc mọi số liệu
 * không cần hover.
 */
export function Card({ title, sub, tools, table, children, className = '' }) {
  const [mode, setMode] = useState('chart');
  return (
    <section className={`card ${className}`}>
      <div className="card-head">
        <div>
          <h3>{title}</h3>
          {sub ? <div className="sub">{sub}</div> : null}
        </div>
        <div className="tools">
          {tools}
          {table ? (
            <div className="seg-toggle" role="group" aria-label="Kiểu hiển thị">
              <button type="button" aria-pressed={mode === 'chart'} onClick={() => setMode('chart')}>Biểu đồ</button>
              <button type="button" aria-pressed={mode === 'table'} onClick={() => setMode('table')}>Bảng</button>
            </div>
          ) : null}
        </div>
      </div>
      <div className="card-body">{mode === 'table' && table ? <DataTable {...table} /> : children}</div>
    </section>
  );
}
