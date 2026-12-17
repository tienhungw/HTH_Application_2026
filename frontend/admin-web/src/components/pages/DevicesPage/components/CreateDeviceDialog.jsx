import { useState } from 'react';
import { useAction } from '../../../../hooks/useAction';
import { deviceService } from '../../../../service/deviceService';
import { Dialog } from '../../../common/Dialog';
import { ErrorBanner } from '../../../common/Feedback';
import { Field } from '../../../common/Field';
import { fieldError } from '../../../../utils/form';

/** Cùng quy tắc với backend: hth- + địa chỉ MAC (6 cặp hex, có thể ngăn bằng : - hoặc dấu cách). */
const DEVICE_CODE = /^[Hh][Tt][Hh]-([0-9A-Fa-f]{2}[:\- ]?){5}[0-9A-Fa-f]{2}$/;

/** Đăng ký vòng đeo mới; thành công → onCreated(thông tin MQTT kèm mật khẩu một lần). */
export function CreateDeviceDialog({ onCreated, onClose }) {
  const [form, setForm] = useState({ deviceCode: '', name: '', model: 'ESP32-MAX30102-NEO-M8N', firmwareVersion: '' });
  const [touched, setTouched] = useState(false);
  const { run, pending, error } = useAction();
  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));
  const code = form.deviceCode.trim();
  const name = form.name.trim();
  const local = {
    deviceCode: !code ? 'Bắt buộc' : DEVICE_CODE.test(code) ? null : 'Dạng hth-<địa chỉ MAC>, ví dụ hth-24:6F:28:AB:CD:EF',
    name: name.length < 2 ? 'Từ 2 đến 100 ký tự' : null,
  };
  const valid = !local.deviceCode && !local.name;
  const submit = async (e) => {
    e.preventDefault();
    setTouched(true);
    if (!valid) return;
    const body = { deviceCode: code, name, model: form.model.trim() || undefined, firmwareVersion: form.firmwareVersion.trim() || undefined };
    const created = await run(() => deviceService.create(body), 'Đã đăng ký thiết bị');
    if (created !== undefined) onCreated(created);
  };
  const err = (k) => (touched ? local[k] : null) ?? fieldError(error, k);
  return (
    <Dialog
      title="Đăng ký thiết bị mới"
      onClose={onClose}
      busy={pending}
      footer={
        <>
          <button type="button" className="btn" onClick={onClose} disabled={pending}>Hủy bỏ</button>
          <button type="submit" form="create-device" className="btn primary" disabled={pending}>{pending ? 'Đang đăng ký…' : 'Đăng ký'}</button>
        </>
      }
    >
      <form id="create-device" className="form" onSubmit={submit} noValidate>
        <div className="dialog-message">
          Firmware in mã thiết bị ra Serial khi khởi động. Sau khi đăng ký, in mã này lên nhãn dán: người dùng nhập mã để ghép vòng đeo vào tài khoản.
        </div>
        <Field label="Mã thiết bị" required placeholder="hth-24:6F:28:AB:CD:EF" maxLength={32} value={form.deviceCode} onChange={set('deviceCode')}
          error={err('deviceCode')} hint="hth- và địa chỉ MAC của ESP32" autoComplete="off" spellCheck={false} />
        <Field label="Tên hiển thị" required placeholder="Vòng tay 01" maxLength={100} value={form.name} onChange={set('name')} error={err('name')} />
        <div className="form-row">
          <Field label="Model" maxLength={50} value={form.model} onChange={set('model')} error={fieldError(error, 'model')} />
          <Field label="Phiên bản firmware" placeholder="1.0.0" maxLength={30} value={form.firmwareVersion} onChange={set('firmwareVersion')}
            error={fieldError(error, 'firmwareVersion')} />
        </div>
        <ErrorBanner error={error} what="Không đăng ký được" />
      </form>
    </Dialog>
  );
}
