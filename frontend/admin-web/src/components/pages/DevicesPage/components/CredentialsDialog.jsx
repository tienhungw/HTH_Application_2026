import { actions } from '../../../../store';
import { Dialog } from '../../../common/Dialog';
import { Icon } from '../../../common/Icon';
import { KeyValue } from '../../../common/KeyValue';

const copy = async (text, what) => {
  try {
    await navigator.clipboard.writeText(text);
    actions.toast(`Đã chép ${what}`);
  } catch {
    actions.toast('Trình duyệt không cho chép, hãy bôi đen và chép tay', 'warning');
  }
};

function Secret({ value, what }) {
  return (
    <div className="secret">
      <code>{value ?? '—'}</code>
      {value ? (
        <button type="button" className="btn ghost sm" aria-label={`Chép ${what}`} title={`Chép ${what}`} onClick={() => copy(String(value), what)}>
          <Icon name="copy" size={16} />
        </button>
      ) : null}
    </div>
  );
}

/** Cấu hình nạp vào firmware dạng #define để chép một lần. */
const firmwareConfig = (c) => [
  `// ${c.name} (${c.deviceCode})`,
  `#define MQTT_HOST "${c.mqtt?.host ?? ''}"`,
  `#define MQTT_PORT ${c.mqtt?.port ?? ''}`,
  `#define MQTT_TLS ${c.mqtt?.tls ? 1 : 0}`,
  `#define MQTT_CLIENT_ID "${c.mqtt?.clientId ?? ''}"`,
  `#define MQTT_USERNAME "${c.mqtt?.username ?? ''}"`,
  `#define MQTT_PASSWORD "${c.mqtt?.password ?? ''}"`,
  `#define TOPIC_TELEMETRY "${c.mqtt?.telemetryTopic ?? ''}"`,
  `#define TOPIC_STATUS "${c.mqtt?.statusTopic ?? ''}"`,
].join('\n');

/**
 * Thông tin kết nối MQTT sau khi đăng ký thiết bị / cấp lại mật khẩu. Mật khẩu chỉ hiện một lần:
 * đóng hộp thoại là không xem lại được.
 */
export function CredentialsDialog({ credentials: c, onClose }) {
  const m = c.mqtt ?? {};
  return (
    <Dialog
      title={`Thông tin kết nối: ${c.deviceCode}`}
      onClose={onClose}
      wide
      footer={
        <>
          <button type="button" className="btn" onClick={() => copy(firmwareConfig(c), 'cấu hình firmware')}><Icon name="copy" /> Chép cấu hình firmware</button>
          <button type="button" className="btn primary" onClick={onClose}>Tôi đã lưu, đóng</button>
        </>
      }
    >
      <div className="form">
        <div className="callout critical">
          <b>Mật khẩu MQTT chỉ hiển thị một lần.</b> Hãy chép và nạp vào firmware ngay; đóng hộp thoại này là không xem lại được
          (chỉ có thể cấp mật khẩu mới).{c.warning ? ` ${c.warning}` : ''}
        </div>
        <KeyValue items={[
          ['Mã thiết bị (in lên nhãn)', <Secret value={c.deviceCode} what="mã thiết bị" />],
          ['Tên', c.name],
          ['Máy chủ', `${m.host ?? '—'}:${m.port ?? '—'}${m.tls ? ' (TLS)' : ''}`],
          ['Client ID', <Secret value={m.clientId} what="client ID" />],
          ['Tên đăng nhập', <Secret value={m.username} what="tên đăng nhập" />],
          ['Mật khẩu', <Secret value={m.password} what="mật khẩu" />],
          ['Topic dữ liệu', <Secret value={m.telemetryTopic} what="topic dữ liệu" />],
          ['Topic trạng thái', <Secret value={m.statusTopic} what="topic trạng thái" />],
        ]} />
      </div>
    </Dialog>
  );
}
