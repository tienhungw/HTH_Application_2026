import { useState } from 'react';
import { useApi } from '../../../../hooks/useApi';
import { clubService } from '../../../../service/clubService';
import { date, dateTime, num } from '../../../../utils/format';
import { label } from '../../../config/labels';
import { SegmentedBar } from '../../../charts/SegmentedBar';
import { ActionDialog } from '../../../common/ActionDialog';
import { Drawer } from '../../../common/Drawer';
import { ErrorBanner, Loading } from '../../../common/Feedback';
import { Icon } from '../../../common/Icon';
import { KeyValue } from '../../../common/KeyValue';
import { Person } from '../../../common/Person';
import { StatusBadge } from '../../../common/StatusBadge';

const ROLES = [['LEADER', 'Trưởng CLB', 'var(--s1)'], ['COLLABORATOR', 'Cộng tác viên', 'var(--s2)'], ['MEMBER', 'Thành viên', 'var(--s3)']];

const DIALOGS = {
  SUSPEND: {
    title: 'Tạm đình chỉ CLB',
    message: 'Mọi thao tác trong CLB bị chặn cho tới khi mở lại. Thành viên nhận thông báo kèm lý do.',
    confirm: 'Tạm đình chỉ',
    danger: true,
    reason: { required: true, label: 'Lý do tạm đình chỉ' },
    success: 'Đã tạm đình chỉ CLB',
    run: (id, reason) => clubService.changeStatus(id, 'SUSPEND', reason),
  },
  REACTIVATE: {
    title: 'Mở lại CLB',
    message: 'CLB hoạt động lại bình thường; thành viên nhận thông báo.',
    confirm: 'Mở lại',
    danger: false,
    reason: null,
    success: 'Đã mở lại CLB',
    run: (id) => clubService.changeStatus(id, 'REACTIVATE'),
  },
  DELETE: {
    title: 'Xóa CLB',
    message: 'Hủy mọi yêu cầu tham gia, lời mời và sự kiện đang mở; mọi thành viên kể cả Trưởng CLB nhận thông báo kèm lý do. Không hoàn tác được.',
    confirm: 'Xóa CLB',
    danger: true,
    reason: { required: true, label: 'Lý do xóa' },
    success: 'Đã xóa CLB',
    run: (id, reason) => clubService.remove(id, reason),
  },
};

/** Chi tiết CLB (cơ cấu thành viên, việc đang chờ) và tạm đình chỉ / mở lại / xóa. */
export function ClubDrawer({ club, onClose, onChanged }) {
  const detail = useApi(() => clubService.detail(club.id), [club.id]);
  const [dialog, setDialog] = useState(null);
  const c = detail.data ?? club;
  const roles = ROLES.map(([k, text, color]) => ({ label: text, value: c.roleCounts?.[k] ?? 0, color }));
  const cfg = dialog ? DIALOGS[dialog] : null;
  return (
    <Drawer title={c.name} onClose={onClose}>
      <div className="action-panel">
        <div className="actions">
          <StatusBadge group="clubStatus" value={c.status} />
          <div style={{ flex: 1 }} />
          {c.status === 'ACTIVE' ? <button type="button" className="btn" onClick={() => setDialog('SUSPEND')}><Icon name="lock" /> Tạm đình chỉ</button> : null}
          {c.status === 'SUSPENDED' ? <button type="button" className="btn primary" onClick={() => setDialog('REACTIVATE')}><Icon name="unlock" /> Mở lại</button> : null}
          {c.status !== 'DELETED' ? <button type="button" className="btn danger-outline" onClick={() => setDialog('DELETE')}><Icon name="trash" /> Xóa CLB</button> : null}
        </div>
        {c.statusReason ? <div className="hint">Lý do: {c.statusReason}</div> : null}
      </div>
      {detail.loading && !detail.data ? <Loading text="Đang tải chi tiết CLB…" /> : null}
      <ErrorBanner error={detail.error} what="Chi tiết CLB" />
      {c.avatarUrl && /^https:\/\//.test(c.avatarUrl) ? <img className="cover" style={{ aspectRatio: '1', width: 120 }} src={c.avatarUrl} alt="" /> : null}
      <KeyValue items={[
        ['Mã CLB', <span className="mono">{c.clubCode}</span>],
        ['Trưởng CLB', <Person name={c.leader?.displayName} url={c.leader?.avatarUrl} />],
        ['Hiển thị', label('visibility', c.visibility)],
        ['Thành viên', num(c.memberCount)],
        ['Sự kiện đã công bố', num(c.publishedEventCount)],
        detail.data ? ['Yêu cầu tham gia đang chờ', num(c.pendingJoinRequestCount)] : null,
        detail.data ? ['Sự kiện chờ duyệt', num(c.pendingEventCount)] : null,
        ['Thành lập', date(c.foundedAt)],
        c.requester ? ['Người xin lập', <Person name={c.requester.displayName} url={c.requester.avatarUrl} />] : null,
        c.deletedAt ? ['Đã xóa lúc', dateTime(c.deletedAt)] : null,
      ]} />
      {detail.data?.roleCounts ? (
        <>
          <h4 className="section-title">Cơ cấu thành viên</h4>
          <SegmentedBar entries={roles} />
        </>
      ) : null}
      <h4 className="section-title">Giới thiệu</h4>
      <div className="prewrap">{c.description || '—'}</div>
      {cfg ? (
        <ActionDialog
          title={`${cfg.title}: ${c.name}`}
          message={cfg.message}
          confirmText={cfg.confirm}
          danger={cfg.danger}
          reason={cfg.reason}
          successText={cfg.success}
          onConfirm={(reason) => cfg.run(c.id, reason)}
          onDone={() => {
            if (dialog === 'DELETE') onClose();
            else detail.reload();
            onChanged();
          }}
          onClose={() => setDialog(null)}
        />
      ) : null}
    </Drawer>
  );
}
