import { num } from '../../../../utils/format';
import { StatusBadge } from '../../../common/StatusBadge';

/** Việc cần admin xử lý; mỗi dòng mở trang danh sách tương ứng. items: [{n, title, sub, to, tone}] */
export function TodoList({ items, onOpen }) {
  return (
    <div className="alerts">
      {items.map((x) => {
        const zero = !x.n;
        return (
          <button key={x.title} className="alert" type="button" onClick={() => onOpen(x.to)}>
            <StatusBadge tone={zero ? 'good' : x.tone} text={zero ? 'Ổn' : 'Cần xem'} />
            <span className="t">
              <span>{x.title}</span>
              <small>{x.sub}</small>
            </span>
            <span className="n">{x.n === undefined ? '—' : num(x.n)}</span>
          </button>
        );
      })}
    </div>
  );
}
