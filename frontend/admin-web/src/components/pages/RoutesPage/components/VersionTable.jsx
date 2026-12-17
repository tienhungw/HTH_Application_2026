import { dateTime, dec } from '../../../../utils/format';
import { StatusBadge } from '../../../common/StatusBadge';
import { Table } from '../../../common/Table';

const ndcgOf = (v) => v.metrics?.ndcg3_core_lopo?.[v.ranker] ?? v.metrics?.ndcg3 ?? v.metrics?.holdout_ndcg3;

export function VersionTable({ page }) {
  const columns = [
    { key: 'v', title: 'Phiên bản', className: 'mono', render: (v) => v.version },
    { key: 's', title: 'Trạng thái', render: (v) => <StatusBadge group="versionStatus" value={v.status} /> },
    { key: 'src', title: 'Nguồn', render: (v) => (v.source === 'BASELINE' ? 'Mô hình gốc' : v.source) },
    { key: 'n', title: 'NDCG@3', numeric: true, render: (v) => (ndcgOf(v) === undefined ? '—' : dec(ndcgOf(v), 3)) },
    { key: 'at', title: 'Tạo lúc', render: (v) => dateTime(v.createdAt) },
  ];
  return <Table columns={columns} rows={page?.items ?? []} rowKey={(v) => v.version} emptyText="Chưa có phiên bản" />;
}
