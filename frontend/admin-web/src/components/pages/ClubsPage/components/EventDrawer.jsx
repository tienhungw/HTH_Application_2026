import { useState } from 'react';
import { clubService } from '../../../../service/clubService';
import { dateTime, num, pct } from '../../../../utils/format';
import { label } from '../../../config/labels';
import { Meter } from '../../../charts/Meter';
import { ActionDialog } from '../../../common/ActionDialog';
import { Drawer } from '../../../common/Drawer';
import { Icon } from '../../../common/Icon';
import { KeyValue } from '../../../common/KeyValue';
import { StatusBadge } from '../../../common/StatusBadge';

/** Admin hủy được sự kiện chờ duyệt hoặc đã đăng mà chưa kết thúc. */
const canCancelEvent = (e) => ['PENDING_APPROVAL', 'PUBLISHED'].includes(e.status) && e.phase !== 'ENDED';

/** Thông tin sự kiện (từ dòng danh sách) và hủy sự kiện kèm lý do. */
export function EventDrawer({ event: e, onClose, onChanged }) {
  const [confirm, setConfirm] = useState(false);
  const fill = e.maxParticipants ? (e.participantCount / e.maxParticipants) * 100 : null;
  return (
    <Drawer title={e.name} onClose={onClose}>
      <div className="action-panel">
        <div className="actions">
          <StatusBadge group="eventStatus" value={e.status} />
          <span className="chip">{label('eventPhase', e.phase)}</span>
          <div style={{ flex: 1 }} />
          {canCancelEvent(e) ? (
            <button type="button" className="btn danger-outline" onClick={() => setConfirm(true)}><Icon name="ban" /> Hủy sự kiện</button>
          ) : null}
        </div>
        <div className="hint">
          {canCancelEvent(e)
            ? 'Hủy sự kiện: người tham gia và Trưởng CLB nhận thông báo kèm lý do.'
            : 'Sự kiện đã kết thúc hoặc đã đóng, không hủy được.'}
        </div>
      </div>
      <KeyValue items={[
        ['CLB', e.clubName],
        ['Loại', label('eventType', e.type)],
        ['Bắt đầu', dateTime(e.startAt)],
        ['Kết thúc', dateTime(e.endAt)],
        ['Người tham gia', e.maxParticipants ? `${num(e.participantCount)} / ${num(e.maxParticipants)}` : num(e.participantCount)],
        e.pausedAt ? ['Tạm dừng từ', dateTime(e.pausedAt)] : null,
        e.statusReason ? ['Lý do trạng thái', e.statusReason] : null,
      ]} />
      {fill !== null ? <Meter label="Lấp đầy chỗ" percent={fill} detail={`${pct(fill, 0)} số chỗ đã có người đăng ký`} /> : null}
      {confirm ? (
        <ActionDialog
          title={`Hủy sự kiện "${e.name}"`}
          message="Người tham gia và Trưởng CLB nhận thông báo kèm lý do. Không hoàn tác được."
          confirmText="Hủy sự kiện"
          danger
          reason={{ required: true, label: 'Lý do hủy' }}
          successText="Đã hủy sự kiện"
          onConfirm={(reason) => clubService.cancelEvent(e.id, reason)}
          onDone={() => {
            onChanged();
            onClose();
          }}
          onClose={() => setConfirm(false)}
        />
      ) : null}
    </Drawer>
  );
}
