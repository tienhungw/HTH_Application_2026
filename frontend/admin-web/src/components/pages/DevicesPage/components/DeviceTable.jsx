import { ago, date, dateTime, num } from '../../../../utils/format';
import { LABELS, enumOptions } from '../../../config/labels';
import { ErrorBanner } from '../../../common/Feedback';
import { Pager } from '../../../common/Pager';
import { Person } from '../../../common/Person';
import { SearchInput } from '../../../common/SearchInput';
import { Select } from '../../../common/Select';
import { StatusBadge } from '../../../common/StatusBadge';
import { Table } from '../../../common/Table';

const SORTS = [['lastSeenAt:desc', 'Hoạt động gần nhất'], ['createdAt:desc', 'Mới tạo trước'], ['deviceCode:asc', 'Mã A→Z']];

export function DeviceTable({ list, onOpen }) {
  const { data, error, loading, filters, setFilter, setPage } = list;
  const columns = [
    { key: 'code', title: 'Mã thiết bị', className: 'mono', render: (d) => d.deviceCode },
    { key: 'name', title: 'Tên / model', render: (d) => <div className="person"><div className="who2"><span>{d.name || '—'}</span><small>{d.model}</small></div></div> },
    { key: 'owner', title: 'Chủ sở hữu', render: (d) => (d.ownerDisplayName ? <Person name={d.ownerDisplayName} sub={d.pairedAt ? `ghép ${date(d.pairedAt)}` : null} /> : <span className="muted">—</span>) },
    { key: 'life', title: 'Vòng đời', render: (d) => <StatusBadge group="lifecycle" value={d.lifecycleStatus} /> },
    { key: 'conn', title: 'Kết nối', render: (d) => <StatusBadge group="connection" value={d.connectionStatus} /> },
    { key: 'seen', title: 'Gửi dữ liệu lần cuối', render: (d) => <span title={dateTime(d.lastSeenAt)}>{ago(d.lastSeenAt)}</span> },
    { key: 'acc', title: 'Tài khoản ghép', numeric: true, render: (d) => num(d.pairedAccountCount) },
    { key: 'created', title: 'Ngày tạo', render: (d) => date(d.createdAt) },
  ];
  return (
    <div>
      <div className="toolbar">
        <SearchInput value={filters.keyword} placeholder="Tìm mã hoặc tên thiết bị…" onSearch={(keyword) => setFilter({ keyword })} />
        <Select label="Vòng đời" value={filters.lifecycleStatus} options={enumOptions('Mọi vòng đời', LABELS.lifecycle)} onChange={(lifecycleStatus) => setFilter({ lifecycleStatus })} />
        <Select label="Kết nối" value={filters.connectionStatus} options={enumOptions('Mọi kết nối', LABELS.connection)} onChange={(connectionStatus) => setFilter({ connectionStatus })} />
        <Select label="Sắp xếp" value={`${filters.sortBy}:${filters.direction}`} options={SORTS}
          onChange={(v) => { const [sortBy, direction] = v.split(':'); setFilter({ sortBy, direction }); }} />
      </div>
      <ErrorBanner error={error} what="Danh sách thiết bị" />
      <div style={{ opacity: loading ? 0.55 : 1 }}>
        {data ? <Table columns={columns} rows={data.items} rowKey={(d) => d.deviceId} onRowClick={onOpen} emptyText="Không có thiết bị phù hợp" /> : null}
        <Pager page={data} onChange={setPage} />
      </div>
    </div>
  );
}
