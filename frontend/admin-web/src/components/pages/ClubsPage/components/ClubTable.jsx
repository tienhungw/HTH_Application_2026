import { date, num } from '../../../../utils/format';
import { LABELS, enumOptions, label } from '../../../config/labels';
import { ErrorBanner } from '../../../common/Feedback';
import { Pager } from '../../../common/Pager';
import { Person } from '../../../common/Person';
import { SearchInput } from '../../../common/SearchInput';
import { Select } from '../../../common/Select';
import { StatusBadge } from '../../../common/StatusBadge';
import { Table } from '../../../common/Table';

const SORTS = [['memberCount:desc', 'Đông thành viên nhất'], ['publishedEventCount:desc', 'Nhiều sự kiện nhất'], ['foundedAt:desc', 'Mới thành lập'], ['name:asc', 'Tên A→Z']];

export function ClubTable({ list, onOpen }) {
  const { data, error, loading, filters, setFilter, setPage } = list;
  const columns = [
    { key: 'code', title: 'Mã', className: 'mono', render: (c) => c.clubCode },
    { key: 'name', title: 'Tên CLB', render: (c) => c.name },
    { key: 'leader', title: 'Trưởng CLB', render: (c) => <Person name={c.leader?.displayName} url={c.leader?.avatarUrl} /> },
    { key: 'vis', title: 'Hiển thị', render: (c) => label('visibility', c.visibility) },
    { key: 'status', title: 'Trạng thái', render: (c) => <span title={c.statusReason || ''}><StatusBadge group="clubStatus" value={c.status} /></span> },
    { key: 'members', title: 'Thành viên', numeric: true, render: (c) => num(c.memberCount) },
    { key: 'events', title: 'Sự kiện', numeric: true, render: (c) => num(c.publishedEventCount) },
    { key: 'founded', title: 'Thành lập', render: (c) => date(c.foundedAt) },
  ];
  return (
    <div>
      <div className="toolbar">
        <SearchInput value={filters.keyword} placeholder="Tìm tên hoặc mã CLB…" onSearch={(keyword) => setFilter({ keyword })} />
        <Select label="Trạng thái" value={filters.status} options={enumOptions('Trạng thái: chưa xóa', LABELS.clubStatus)} onChange={(status) => setFilter({ status })} />
        <Select label="Hiển thị" value={filters.visibility} options={enumOptions('Mọi kiểu hiển thị', LABELS.visibility)} onChange={(visibility) => setFilter({ visibility })} />
        <Select label="Sắp xếp" value={`${filters.sortBy}:${filters.direction}`} options={SORTS}
          onChange={(v) => { const [sortBy, direction] = v.split(':'); setFilter({ sortBy, direction }); }} />
      </div>
      <ErrorBanner error={error} what="Danh sách CLB" />
      <div style={{ opacity: loading ? 0.55 : 1 }}>
        {data ? <Table columns={columns} rows={data.items} rowKey={(c) => c.id} onRowClick={onOpen} emptyText="Không có CLB phù hợp" /> : null}
        <Pager page={data} onChange={setPage} />
      </div>
    </div>
  );
}
