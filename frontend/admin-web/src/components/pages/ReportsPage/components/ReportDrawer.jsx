import { useState } from 'react';
import { useApi } from '../../../../hooks/useApi';
import { reportService } from '../../../../service/reportService';
import { dateTime } from '../../../../utils/format';
import { label } from '../../../config/labels';
import { ActionDialog } from '../../../common/ActionDialog';
import { Drawer } from '../../../common/Drawer';
import { ErrorBanner } from '../../../common/Feedback';
import { Icon } from '../../../common/Icon';
import { KeyValue } from '../../../common/KeyValue';
import { Person } from '../../../common/Person';
import { StatusBadge } from '../../../common/StatusBadge';

/** Chuyển trạng thái hợp lệ (giống backend): xong (RESOLVED / REJECTED) thì không đổi được nữa. */
const NEXT = { PENDING: ['IN_PROGRESS', 'RESOLVED', 'REJECTED'], IN_PROGRESS: ['RESOLVED', 'REJECTED'] };
const STEP = {
  IN_PROGRESS: { button: 'Nhận xử lý', icon: 'clock', className: 'btn', title: 'Chuyển sang "Đang xử lý"', note: false, success: 'Đã nhận xử lý' },
  RESOLVED: { button: 'Đã giải quyết', icon: 'check', className: 'btn primary', title: 'Đánh dấu đã giải quyết', note: true, success: 'Đã giải quyết phản hồi' },
  REJECTED: { button: 'Từ chối', icon: 'ban', className: 'btn danger-outline', title: 'Từ chối phản hồi', note: true, success: 'Đã từ chối phản hồi' },
};

/**
 * Nội dung phản hồi, đối tượng bị báo cáo (ảnh chụp lúc gửi), tệp đính kèm (chỉ link https) và xử lý:
 * nhận xử lý → giải quyết / từ chối kèm ghi chú gửi cho người báo cáo.
 */
export function ReportDrawer({ report, onClose, onChanged }) {
  const detail = useApi(() => reportService.detail(report.id), [report.id]);
  const [step, setStep] = useState(null);
  const x = detail.data ?? report;
  const snapshot = x.targetSnapshot && typeof x.targetSnapshot === 'object' ? Object.entries(x.targetSnapshot) : [];
  const files = (x.attachments ?? []).map((a) => (typeof a === 'string' ? a : a?.url)).filter((u) => u && /^https:\/\//.test(u));
  const next = NEXT[x.status] ?? [];
  return (
    <Drawer title={x.title || 'Phản hồi'} onClose={onClose}>
      <div className="action-panel">
        <div className="actions">
          <StatusBadge group="reportStatus" value={x.status} />
          <div style={{ flex: 1 }} />
          {next.map((s) => (
            <button key={s} type="button" className={STEP[s].className} onClick={() => setStep(s)}>
              <Icon name={STEP[s].icon} /> {STEP[s].button}
            </button>
          ))}
        </div>
        <div className="hint">
          {next.length
            ? 'Giải quyết hoặc từ chối cần ghi chú; người gửi nhận thông báo kèm ghi chú này.'
            : 'Phản hồi đã đóng, không đổi trạng thái được nữa.'}
        </div>
      </div>
      <ErrorBanner error={detail.error} what="Chi tiết phản hồi" />
      <KeyValue items={[
        ['Loại', label('reportType', x.type)],
        ['Trạng thái', <StatusBadge group="reportStatus" value={x.status} />],
        ['Người gửi', <Person name={x.reporter?.displayName} url={x.reporter?.avatarUrl} />],
        ['Gửi lúc', dateTime(x.createdAt)],
        ['Người xử lý', x.handledBy?.displayName ?? '—'],
        ['Xử lý lúc', dateTime(x.handledAt)],
        ['Ghi chú admin', x.adminNote || '—'],
      ]} />
      <h4 className="section-title">Nội dung</h4>
      <div className="prewrap">{x.content || '—'}</div>
      {snapshot.length ? (
        <>
          <h4 className="section-title">Đối tượng bị báo cáo (ảnh chụp lúc gửi)</h4>
          <KeyValue items={snapshot.map(([k, v]) => [k, typeof v === 'object' && v !== null ? JSON.stringify(v) : String(v ?? '—')])} />
        </>
      ) : null}
      {files.length ? (
        <>
          <h4 className="section-title">Tệp đính kèm</h4>
          <div className="chips">
            {files.map((u, i) => <a key={u} className="chip" href={u} target="_blank" rel="noopener noreferrer">Tệp {i + 1}</a>)}
          </div>
        </>
      ) : null}
      {step ? (
        <ActionDialog
          title={STEP[step].title}
          message={step === 'IN_PROGRESS' ? 'Người gửi được báo là phản hồi đang được xử lý.' : 'Người gửi nhận thông báo kèm ghi chú bên dưới.'}
          confirmText={STEP[step].button}
          danger={step === 'REJECTED'}
          reason={{
            required: STEP[step].note,
            label: 'Ghi chú gửi người báo cáo',
            min: 1,
            max: 1000,
            field: 'adminNote',
            hint: STEP[step].note ? 'Bắt buộc, tối đa 1000 ký tự.' : 'Không bắt buộc, tối đa 1000 ký tự.',
          }}
          successText={STEP[step].success}
          onConfirm={(note) => reportService.changeStatus(x.id, step, note)}
          onDone={() => {
            detail.reload();
            onChanged?.();
          }}
          onClose={() => setStep(null)}
        />
      ) : null}
    </Drawer>
  );
}
