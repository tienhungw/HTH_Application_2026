import { useState } from 'react';
import { clubService } from '../../../../service/clubService';
import { ago, dateTime, num } from '../../../../utils/format';
import { LABELS, enumOptions, label } from '../../../config/labels';
import { ActionDialog } from '../../../common/ActionDialog';
import { Card } from '../../../common/Card';
import { Drawer } from '../../../common/Drawer';
import { ErrorBanner } from '../../../common/Feedback';
import { Icon } from '../../../common/Icon';
import { KeyValue } from '../../../common/KeyValue';
import { Pager } from '../../../common/Pager';
import { Person } from '../../../common/Person';
import { SearchInput } from '../../../common/SearchInput';
import { Select } from '../../../common/Select';
import { StatusBadge } from '../../../common/StatusBadge';
import { Table } from '../../../common/Table';
import { useApi } from '../../../../hooks/useApi';

/** Hộp thoại duyệt / từ chối một yêu cầu tạo CLB. */
function ReviewDialog({ request: q, action, onDone, onClose }) {
  const approve = action === 'APPROVE';
  return (
    <ActionDialog
      title={approve ? `Duyệt CLB "${q.name}"` : `Từ chối CLB "${q.name}"`}
      message={approve
        ? `CLB được tạo ngay, ${q.requester?.displayName ?? 'người gửi'} trở thành Trưởng CLB.`
        : 'Người gửi nhận thông báo kèm lý do từ chối.'}
      confirmText={approve ? 'Duyệt và tạo CLB' : 'Từ chối'}
      danger={!approve}
      reason={approve ? null : { required: true, label: 'Lý do từ chối' }}
      successText={approve ? 'Đã duyệt, CLB đã được tạo' : 'Đã từ chối yêu cầu'}
      onConfirm={(reason) => clubService.reviewRequest(q.id, action, reason)}
      onDone={onDone}
      onClose={onClose}
    />
  );
}

/** Chi tiết yêu cầu: mô tả, ảnh đại diện, số CLB người gửi đang làm Leader. */
function RequestDrawer({ request, onClose, onReview }) {
  const detail = useApi(() => clubService.requestDetail(request.id), [request.id]);
  const q = detail.data ?? request;
  return (
    <Drawer title={`Yêu cầu tạo CLB: ${q.name}`} onClose={onClose}>
      {q.status === 'PENDING' ? (
        <div className="action-panel">
          <div className="actions">
            <StatusBadge group="requestStatus" value={q.status} />
            <div style={{ flex: 1 }} />
            <button type="button" className="btn danger-outline" onClick={() => onReview(q, 'REJECT')}><Icon name="ban" /> Từ chối</button>
            <button type="button" className="btn primary" onClick={() => onReview(q, 'APPROVE')}><Icon name="check" /> Duyệt</button>
          </div>
        </div>
      ) : null}
      <ErrorBanner error={detail.error} what="Chi tiết yêu cầu" />
      {q.avatarUrl && /^https:\/\//.test(q.avatarUrl) ? <img className="cover" style={{ aspectRatio: '1', width: 120 }} src={q.avatarUrl} alt="" /> : null}
      <KeyValue items={[
        ['Tên CLB', q.name],
        ['Trạng thái', <StatusBadge group="requestStatus" value={q.status} />],
        ['Hiển thị', label('visibility', q.visibility)],
        ['Người gửi', <Person name={q.requester?.displayName} sub={`đang làm Leader ${num(q.requesterLedClubCount)} CLB`} url={q.requester?.avatarUrl} />],
        ['Gửi lúc', dateTime(q.createdAt)],
        q.reviewedAt ? ['Xét duyệt', `${q.reviewedBy?.displayName ?? '—'} lúc ${dateTime(q.reviewedAt)}`] : null,
        q.rejectReason ? ['Lý do từ chối', q.rejectReason] : null,
      ]} />
      <h4 className="section-title">Mô tả</h4>
      <div className="prewrap">{q.description || '—'}</div>
    </Drawer>
  );
}

/** Yêu cầu tạo CLB: mặc định đang chờ, chờ lâu nhất trước; duyệt / từ chối ngay trên dòng hoặc trong chi tiết. */
export function ClubRequests({ list, onChanged }) {
  const { data, error, loading, filters, setFilter, setPage } = list;
  const [open, setOpen] = useState(null);
  const [review, setReview] = useState(null);
  const columns = [
    { key: 'name', title: 'Tên CLB', render: (q) => q.name },
    { key: 'by', title: 'Người gửi', render: (q) => <Person name={q.requester?.displayName} sub={`đang làm Leader ${num(q.requesterLedClubCount)} CLB`} url={q.requester?.avatarUrl} /> },
    { key: 'vis', title: 'Hiển thị', render: (q) => label('visibility', q.visibility) },
    { key: 'status', title: 'Trạng thái', render: (q) => <StatusBadge group="requestStatus" value={q.status} /> },
    { key: 'at', title: 'Gửi lúc', render: (q) => <span title={dateTime(q.createdAt)}>{ago(q.createdAt)}</span> },
    {
      key: 'act',
      title: '',
      render: (q) => (q.status === 'PENDING' ? (
        <div className="row-actions" onClick={(e) => e.stopPropagation()} onKeyDown={(e) => e.stopPropagation()}>
          <button type="button" className="btn sm danger-outline" onClick={() => setReview({ q, action: 'REJECT' })}>Từ chối</button>
          <button type="button" className="btn sm primary" onClick={() => setReview({ q, action: 'APPROVE' })}>Duyệt</button>
        </div>
      ) : null),
    },
  ];
  const pending = filters.status === 'PENDING' ? data?.totalElements : undefined;
  return (
    <Card
      title={pending !== undefined ? `Yêu cầu tạo CLB (${num(pending)} đang chờ)` : 'Yêu cầu tạo CLB'}
      sub="Duyệt thì CLB được tạo ngay và người gửi thành Trưởng CLB; từ chối cần lý do"
    >
      <div className="toolbar">
        <SearchInput value={filters.keyword} placeholder="Tìm theo tên CLB…" onSearch={(keyword) => setFilter({ keyword })} />
        <Select label="Trạng thái yêu cầu" value={filters.status} options={enumOptions('Mọi trạng thái', LABELS.requestStatus)} onChange={(status) => setFilter({ status })} />
      </div>
      <ErrorBanner error={error} what="Yêu cầu tạo CLB" />
      <div style={{ opacity: loading ? 0.55 : 1 }}>
        {data ? <Table columns={columns} rows={data.items} rowKey={(q) => q.id} onRowClick={setOpen} emptyText="Không có yêu cầu nào" /> : null}
        <Pager page={data} onChange={setPage} />
      </div>
      {open ? <RequestDrawer request={open} onClose={() => setOpen(null)} onReview={(q, action) => setReview({ q, action })} /> : null}
      {review ? (
        <ReviewDialog
          request={review.q}
          action={review.action}
          onDone={() => {
            setOpen(null);
            onChanged();
          }}
          onClose={() => setReview(null)}
        />
      ) : null}
    </Card>
  );
}
