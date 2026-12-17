import { useState } from 'react';
import { useAction } from '../../hooks/useAction';
import { Dialog } from './Dialog';
import { ErrorBanner } from './Feedback';
import { fieldError } from '../../utils/form';
import { Field } from './Field';

/**
 * Hộp thoại xác nhận một thao tác, có thể kèm ô lý do / ghi chú.
 *  - reason: null (không hỏi) | { label, required, min = 5, max = 500, hint, field = 'reason' }
 *  - onConfirm(text) chạy thao tác; thành công → báo `successText`, gọi onDone(kết quả) rồi đóng.
 *  - danger: nút xác nhận màu đỏ (thao tác khó hoàn tác).
 */
export function ActionDialog({ title, message, confirmText = 'Xác nhận', danger = false, reason = null, successText, onConfirm, onDone, onClose }) {
  const [text, setText] = useState('');
  const { run, pending, error } = useAction();
  const min = reason?.min ?? 5;
  const max = reason?.max ?? 500;
  const trimmed = text.trim();
  const tooShort = reason && (reason.required || trimmed.length > 0) && trimmed.length < min;
  const submit = async (e) => {
    e.preventDefault();
    if (tooShort) return;
    const result = await run(() => onConfirm(trimmed || undefined), successText);
    if (result !== undefined) {
      onDone?.(result);
      onClose();
    }
  };
  return (
    <Dialog
      title={title}
      onClose={onClose}
      busy={pending}
      footer={
        <>
          <button type="button" className="btn" onClick={onClose} disabled={pending}>Hủy bỏ</button>
          <button type="submit" form="action-dialog-form" className={`btn ${danger ? 'danger' : 'primary'}`} disabled={pending || tooShort}>
            {pending ? 'Đang gửi…' : confirmText}
          </button>
        </>
      }
    >
      <form id="action-dialog-form" onSubmit={submit} className="form">
        {message ? <div className="dialog-message">{message}</div> : null}
        {reason ? (
          <Field
            as="textarea"
            label={reason.label ?? 'Lý do'}
            required={reason.required}
            rows={4}
            maxLength={max}
            counter={max}
            value={text}
            onChange={(e) => setText(e.target.value)}
            hint={reason.hint ?? (reason.required ? `Bắt buộc, ${min}–${max} ký tự.` : `Không bắt buộc; nếu nhập thì ít nhất ${min} ký tự.`)}
            error={fieldError(error, reason.field ?? 'reason')}
          />
        ) : null}
        <ErrorBanner error={error} what="Không thực hiện được" />
      </form>
    </Dialog>
  );
}
