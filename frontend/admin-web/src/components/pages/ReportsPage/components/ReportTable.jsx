import { ago, dateTime } from '../../../../utils/format';
import { LABELS, enumOptions, label } from '../../../config/labels';
import { ErrorBanner } from '../../../common/Feedback';
import { Pager } from '../../../common/Pager';
import { Person } from '../../../common/Person';
import { SearchInput } from '../../../common/SearchInput';
import { Select } from '../../../common/Select';
import { StatusBadge } from '../../../common/StatusBadge';
import { Table } from '../../../common/Table';

export function ReportTable({ list, onOpen }) {
  const { data, error, loading, filters, setFilter, setPage } = list;
  const columns = [
    { key: 'title', title: 'Tiêu đề', render: (x) => x.title || '(không tiêu đề)' },
    { key: 'type', title: 'Loại', render: (x) => label('reportType', x.type) },
    { key: 'by', title: 'Người gửi', render: (x) => <Person name={x.reporter?.displayName} url={x.reporter?.avatarUrl} /> },
    { key: 'status', title: 'Trạng thái', render: (x) => <StatusBadge group="reportStatus" value={x.status} /> },
    { key: 'at', title: 'Gửi lúc', render: (x) => <span title={dateTime(x.createdAt)}>{ago(x.createdAt)}</span> },
    { key: 'handler', title: 'Người xử lý', render: (x) => x.handledBy?.displayName ?? '—' },
  ];
  return (
    <div>
      <div className="toolbar">
        <SearchInput value={filters.keyword} placeholder="Tìm trong tiêu đề…" onSearch={(keyword) => setFilter({ keyword })} />
        <Select label="Loại" value={filters.type} options={enumOptions('Mọi loại', LABELS.reportType)} onChange={(type) => setFilter({ type })} />
        <Select label="Trạng thái" value={filters.status} options={enumOptions('Mọi trạng thái', LABELS.reportStatus)} onChange={(status) => setFilter({ status })} />
      </div>
      <ErrorBanner error={error} what="Danh sách phản hồi" />
      <div style={{ opacity: loading ? 0.55 : 1 }}>
        {data ? <Table columns={columns} rows={data.items} rowKey={(x) => x.id} onRowClick={onOpen} emptyText="Không có phản hồi phù hợp" /> : null}
        <Pager page={data} onChange={setPage} />
      </div>
    </div>
  );
}
