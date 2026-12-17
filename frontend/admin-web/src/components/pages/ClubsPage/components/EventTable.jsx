import { date, num } from '../../../../utils/format';
import { LABELS, enumOptions, label } from '../../../config/labels';
import { ErrorBanner } from '../../../common/Feedback';
import { Pager } from '../../../common/Pager';
import { SearchInput } from '../../../common/SearchInput';
import { Select } from '../../../common/Select';
import { StatusBadge } from '../../../common/StatusBadge';
import { Table } from '../../../common/Table';

export function EventTable({ list, onOpen }) {
  const { data, error, loading, filters, setFilter, setPage } = list;
  const columns = [
    { key: 'name', title: 'Sự kiện', render: (e) => <>{e.name}{e.pausedAt ? <span className="chip" style={{ marginLeft: 6 }}>tạm dừng</span> : null}</> },
    { key: 'club', title: 'CLB', render: (e) => e.clubName },
    { key: 'type', title: 'Loại', render: (e) => label('eventType', e.type) },
    { key: 'time', title: 'Thời gian', render: (e) => `${date(e.startAt)} → ${date(e.endAt)}` },
    { key: 'phase', title: 'Giai đoạn', render: (e) => label('eventPhase', e.phase) },
    { key: 'status', title: 'Trạng thái', render: (e) => <span title={e.statusReason || ''}><StatusBadge group="eventStatus" value={e.status} /></span> },
    { key: 'joined', title: 'Tham gia', numeric: true, render: (e) => (e.maxParticipants ? `${num(e.participantCount)} / ${num(e.maxParticipants)}` : num(e.participantCount)) },
  ];
  return (
    <div>
      <div className="toolbar">
        <SearchInput value={filters.keyword} placeholder="Tìm tên sự kiện…" onSearch={(keyword) => setFilter({ keyword })} />
        <Select label="Trạng thái" value={filters.status} options={enumOptions('Mọi trạng thái', LABELS.eventStatus)} onChange={(status) => setFilter({ status })} />
        <Select label="Loại" value={filters.type} options={enumOptions('Mọi loại', LABELS.eventType)} onChange={(type) => setFilter({ type })} />
        <Select label="Giai đoạn" value={filters.phase} options={enumOptions('Mọi giai đoạn', LABELS.eventPhase)} onChange={(phase) => setFilter({ phase })} />
      </div>
      <ErrorBanner error={error} what="Danh sách sự kiện" />
      <div style={{ opacity: loading ? 0.55 : 1 }}>
        {data ? <Table columns={columns} rows={data.items} rowKey={(e) => e.id} onRowClick={onOpen} emptyText="Không có sự kiện phù hợp" /> : null}
        <Pager page={data} onChange={setPage} />
      </div>
    </div>
  );
}
