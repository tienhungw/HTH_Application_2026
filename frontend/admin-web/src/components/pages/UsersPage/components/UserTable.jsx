import { date, dateTime, dec, num } from '../../../../utils/format';
import { LABELS, enumOptions } from '../../../config/labels';
import { ErrorBanner } from '../../../common/Feedback';
import { Pager } from '../../../common/Pager';
import { Person } from '../../../common/Person';
import { SearchInput } from '../../../common/SearchInput';
import { Select } from '../../../common/Select';
import { StatusBadge } from '../../../common/StatusBadge';
import { Table } from '../../../common/Table';

const SORTS = [['createdAt:desc', 'Mới tạo trước'], ['createdAt:asc', 'Cũ trước'], ['totalDistanceM:desc', 'Chạy nhiều nhất'], ['displayName:asc', 'Tên A→Z']];

export function UserTable({ list, onOpen }) {
  const { data, error, loading, filters, setFilter, setPage } = list;
  const columns = [
    { key: 'name', title: 'Người dùng', render: (u) => <Person name={u.displayName} sub={u.email} url={u.avatarUrl} /> },
    { key: 'phone', title: 'Số điện thoại', className: 'mono', render: (u) => u.phoneNumber || '—' },
    { key: 'status', title: 'Trạng thái', render: (u) => <StatusBadge group="accountStatus" value={u.accountStatus} /> },
    { key: 'onb', title: 'Onboarding', render: (u) => (u.onboardingCompleted ? 'Đã xong' : 'Chưa') },
    { key: 'runs', title: 'Buổi chạy', numeric: true, render: (u) => num(u.totalRuns) },
    { key: 'km', title: 'Quãng đường', numeric: true, render: (u) => `${dec(u.totalDistanceKm, 1)} km` },
    { key: 'created', title: 'Ngày tạo', render: (u) => <span title={dateTime(u.createdAt)}>{date(u.createdAt)}</span> },
  ];
  return (
    <div>
      <div className="toolbar">
        <SearchInput value={filters.keyword} placeholder="Tìm tên, email, số điện thoại…" onSearch={(keyword) => setFilter({ keyword })} />
        <Select label="Trạng thái" value={filters.status} options={enumOptions('Mọi trạng thái', LABELS.accountStatus, ['DELETED'])} onChange={(status) => setFilter({ status })} />
        <Select label="Onboarding" value={filters.onboardingCompleted} options={[['', 'Onboarding: tất cả'], ['true', 'Đã hoàn tất'], ['false', 'Chưa hoàn tất']]}
          onChange={(onboardingCompleted) => setFilter({ onboardingCompleted })} />
        <Select label="Sắp xếp" value={`${filters.sortBy}:${filters.direction}`} options={SORTS}
          onChange={(v) => { const [sortBy, direction] = v.split(':'); setFilter({ sortBy, direction }); }} />
      </div>
      <ErrorBanner error={error} what="Danh sách người dùng" />
      <div style={{ opacity: loading ? 0.55 : 1 }}>
        {data ? <Table columns={columns} rows={data.items} rowKey={(u) => u.userId} onRowClick={onOpen} emptyText="Không có người dùng phù hợp" /> : null}
        <Pager page={data} onChange={setPage} />
      </div>
    </div>
  );
}
