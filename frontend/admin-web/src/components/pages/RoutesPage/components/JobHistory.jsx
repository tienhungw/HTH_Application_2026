import { ago, dateTime } from '../../../../utils/format';
import { label } from '../../../config/labels';
import { ErrorBanner } from '../../../common/Feedback';
import { Pager } from '../../../common/Pager';
import { StatusBadge } from '../../../common/StatusBadge';
import { Table } from '../../../common/Table';

const JOB_TONE = { SUCCEEDED: 'good', ACTIVATED: 'good', SKIPPED: 'neutral', FAILED: 'critical', RUNNING: 'warning', REJECTED: 'serious' };

export function JobHistory({ list }) {
  const { data, error, loading, setPage } = list;
  const columns = [
    { key: 'at', title: 'Bắt đầu', render: (j) => <span title={dateTime(j.startedAt)}>{ago(j.startedAt)}</span> },
    { key: 'by', title: 'Kích hoạt bởi', render: (j) => label('jobTrigger', j.trigger) },
    { key: 'status', title: 'Kết quả', render: (j) => <StatusBadge tone={JOB_TONE[j.status] ?? 'neutral'} text={label('jobStatus', j.status)} /> },
    { key: 'ver', title: 'Phiên bản mới', className: 'mono', render: (j) => j.modelVersion ?? '—' },
    { key: 'msg', title: 'Ghi chú', render: (j) => (j.message === 'Thresholds not met' ? 'Chưa đủ ngưỡng dữ liệu' : j.message ?? '—') },
  ];
  return (
    <div>
      <ErrorBanner error={error} what="Lịch sử job" />
      <div style={{ opacity: loading ? 0.55 : 1 }}>
        {data ? <Table columns={columns} rows={data.items} rowKey={(j) => j.id} emptyText="Chưa có job nào" /> : null}
        <Pager page={data} onChange={setPage} />
      </div>
    </div>
  );
}
