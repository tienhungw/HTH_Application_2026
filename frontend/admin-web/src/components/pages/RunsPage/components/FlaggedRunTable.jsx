import { dateTime, km } from '../../../../utils/format';
import { LABELS, enumOptions, label } from '../../../config/labels';
import { ErrorBanner } from '../../../common/Feedback';
import { Pager } from '../../../common/Pager';
import { Select } from '../../../common/Select';
import { StatusBadge } from '../../../common/StatusBadge';
import { Table } from '../../../common/Table';

const STATUS_OPTIONS = [['SUSPECTED', 'Chờ xem xét'], ['CONFIRMED_CHEAT', 'Đã xác nhận gian lận'], ['CLEARED', 'Đã xác nhận hợp lệ']];

export function FlaggedRunTable({ list, onOpen }) {
  const { data, error, loading, filters, setFilter, setPage } = list;
  const columns = [
    { key: 'start', title: 'Bắt đầu', render: (x) => dateTime(x.startedAt) },
    { key: 'user', title: 'Người chạy', className: 'mono', render: (x) => <span title={x.userId}>{x.userId.slice(0, 8)}</span> },
    { key: 'status', title: 'Trạng thái', render: (x) => <StatusBadge group="runStatus" value={x.status} /> },
    { key: 'km', title: 'Quãng đường', numeric: true, render: (x) => km(x.distanceMeters, 2) },
    { key: 'reasons', title: 'Lý do', render: (x) => <div className="chips">{(x.integrityReasons ?? []).map((k) => <span key={k} className="chip">{label('integrityReason', k)}</span>)}</div> },
    { key: 'verdict', title: 'Kết luận', render: (x) => <StatusBadge group="integrityStatus" value={x.integrityStatus} /> },
    { key: 'counted', title: 'Tính thành tích', render: (x) => (x.counted ? 'Có' : 'Không') },
  ];
  return (
    <div>
      <div className="toolbar">
        <Select label="Kết luận" value={filters.status} options={STATUS_OPTIONS} onChange={(status) => setFilter({ status })} />
        <Select label="Lý do" value={filters.reason} options={enumOptions('Mọi lý do', LABELS.integrityReason)} onChange={(reason) => setFilter({ reason })} />
      </div>
      <ErrorBanner error={error} what="Buổi chạy bị gắn cờ" />
      <div style={{ opacity: loading ? 0.55 : 1 }}>
        {data ? <Table columns={columns} rows={data.items} rowKey={(x) => x.runId} onRowClick={onOpen} emptyText="Không có buổi chạy nào trong mục này" /> : null}
        <Pager page={data} onChange={setPage} />
      </div>
    </div>
  );
}
